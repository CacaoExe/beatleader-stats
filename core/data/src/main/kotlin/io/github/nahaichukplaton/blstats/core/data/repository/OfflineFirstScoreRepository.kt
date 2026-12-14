package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import io.github.nahaichukplaton.blstats.core.database.ScoreListStore
import io.github.nahaichukplaton.blstats.core.database.dao.MapDao
import io.github.nahaichukplaton.blstats.core.database.dao.ScoreDao
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.ScoreStatsDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * [ScoreRepository] поверх Room и BeatLeader.
 *
 * Сбой базы (например, нет места на диске) не бросается исключением: метод с `DataResult` отдаёт `Failure`.
 * Если запись только кэширует уже полученное из сети, данные отдаются, а сбой попадает в лог.
 */
@Suppress("TooManyFunctions", "LongParameterList")
internal class OfflineFirstScoreRepository @Inject constructor(
    private val network: BeatLeaderDataSource,
    private val scoreStats: ScoreStatsDataSource,
    private val store: ScoreListStore,
    private val scoreDao: ScoreDao,
    private val mapDao: MapDao,
    private val stamps: CacheStampStore,
    private val log: DataLog,
) : ScoreRepository {
    @OptIn(ExperimentalPagingApi::class)
    override fun observeScores(playerId: String, sort: ScoreSort, search: String?): Flow<PagingData<Score>> = Pager(
        config = PagingConfig(pageSize = PAGE_SIZE),
        remoteMediator = ScoreRemoteMediator(playerId, sort, search, network, store, PAGE_SIZE),
        pagingSourceFactory = { store.pagingSource(playerId, sort, search) },
    ).flow.map { page -> page.map { it.toModel() } }

    override suspend fun getTopScores(playerId: String, count: Int, force: Boolean): DataResult<List<Score>> =
        log.guardStorage("load the top scores") { loadTopScores(playerId, count, force) }

    private suspend fun loadTopScores(playerId: String, count: Int, force: Boolean): DataResult<List<Score>> {
        val limit = count.coerceIn(1, ScoreRepository.MAX_TOP_SCORES)
        val stampKey = CacheStampStore.topKey(playerId, limit)
        if (!force && stamps.isFresh(stampKey)) {
            return DataResult.Success(store.getTopScores(playerId, limit).map { it.toModel() })
        }
        return when (val fresh = network.getPlayerScores(playerId, ScoreSort.Top, page = 1, count = limit)) {
            is DataResult.Success -> {
                val scores = fresh.data.items.take(limit)
                // Списки для экрана скоров не трогаем: у них свой порядок и свои ключи страниц.
                log.bestEffort("cache the top scores") {
                    store.saveTopScores(playerId, scores)
                    stamps.stamp(stampKey)
                }
                DataResult.Success(scores)
            }
            is DataResult.Failure -> {
                val cachedTop = store.getTopScores(playerId, limit)
                val cached = cachedTop.ifEmpty { store.getScores(playerId, ScoreSort.Top, limit) }.map { it.toModel() }
                if (fresh.error == DataError.NotFound || cached.isEmpty()) fresh else DataResult.Success(cached)
            }
        }
    }

    override suspend fun getLatestScore(playerId: String): Score? = scoreDao.getLatestScore(playerId)?.toModel()

    override suspend fun refreshLatestScore(playerId: String): DataResult<Unit> {
        val page = network.getPlayerScores(playerId, ScoreSort.Recent, page = 1, count = 1)
        return log.guardStorage("store the latest score") {
            // Списки экрана скоров не трогаем: пишем только сами скоры и их карты.
            page.map { store.saveScores(it.items.take(1)) }
        }
    }

    override suspend fun getCachedTopScores(playerId: String, count: Int): List<Score>? {
        val limit = count.coerceIn(1, ScoreRepository.MAX_TOP_SCORES)
        return stamps.get(CacheStampStore.topKey(playerId, limit))
            ?.let { store.getTopScores(playerId, limit).map { it.toModel() } }
    }

    override suspend fun getCachedScoreOnMap(playerId: String, key: LeaderboardKey): CachedScoreOnMap {
        val score = scoreDao.getScoreOnMap(playerId, key.hash, key.difficulty.apiValue, key.mode)?.toModel()
        return when {
            score != null -> CachedScoreOnMap.Played(score)
            stamps.get(scoreOnMapStampKey(playerId, key))?.empty == true -> CachedScoreOnMap.NotPlayed
            else -> CachedScoreOnMap.Unknown
        }
    }

    /**
     * Сначала кэш: скор, открытый из списка, уже лежит в базе вместе с картой.
     *
     * При промахе идём в сеть, но результат не кэшируем: `/score/{id}` не отдаёт bpm карты,
     * и запись испортила бы данные карты в базе.
     */
    override suspend fun getScore(scoreId: Long): DataResult<Score> = log.guardStorage("read the score") {
        scoreDao.getScore(scoreId)?.let { DataResult.Success(it.toModel()) } ?: network.getScore(scoreId)
    }

    override suspend fun getScoreStats(scoreId: Long): DataResult<ScoreStats> = scoreStats.getScoreStats(scoreId)

    /**
     * Свежий скор берётся из сети и кладётся в кэш; если сеть недоступна, возвращается закэшированный.
     * Ответ «не играл» тоже запоминается со временем, чтобы 404 не повторялся.
     *
     * Эндпоинту нужны данные карты, поэтому карта должна быть в кэше (при сравнении она приходит
     * со скорами первого игрока). Иначе — ошибка `Unknown`.
     */
    override suspend fun getScoreOnMap(
        playerId: String,
        key: LeaderboardKey,
        force: Boolean,
    ): DataResult<Score?> = log.guardStorage("load the score on the map") {
        val map = mapDao.getMap(key.hash)?.toModel()
        if (map == null) {
            DataResult.Failure(DataError.Unknown("Map ${key.hash} is not cached"))
        } else {
            fetchScoreOnMap(playerId, key, map, force)
        }
    }

    private fun scoreOnMapStampKey(playerId: String, key: LeaderboardKey) =
        CacheStampStore.scoreOnMapKey(playerId, key.hash, key.difficulty.apiValue, key.mode)

    private suspend fun fetchScoreOnMap(
        playerId: String,
        key: LeaderboardKey,
        map: MapInfo,
        force: Boolean,
    ): DataResult<Score?> {
        val stampKey = scoreOnMapStampKey(playerId, key)
        val stamp = stamps.get(stampKey)
        val cached = scoreDao.getScoreOnMap(playerId, key.hash, key.difficulty.apiValue, key.mode)?.toModel()
        val freshAnswer = if (!force && stamps.isFresh(stamp)) {
            when {
                cached != null -> DataResult.Success(cached)
                stamp?.empty == true -> DataResult.Success(null)
                else -> null
            }
        } else {
            null
        }
        return freshAnswer ?: requestScoreOnMap(playerId, key, map, stampKey, cached)
    }

    private suspend fun requestScoreOnMap(
        playerId: String,
        key: LeaderboardKey,
        map: MapInfo,
        stampKey: String,
        cached: Score?,
    ): DataResult<Score?> {
        val difficultyValue = key.difficulty.apiValue
        val difficulty = scoreDao.getAnyScoreOnMap(key.hash, difficultyValue, key.mode)?.toModel()?.difficulty
            ?: MapDifficulty(key.difficulty, key.mode, stars = null, ranked = false)

        val fresh = network.getScoreOnMap(playerId, map, difficulty)
        return if (fresh is DataResult.Success) {
            log.bestEffort("cache the score on the map") {
                fresh.data?.let { store.saveScores(listOf(it)) }
                stamps.stamp(stampKey, empty = fresh.data == null)
            }
            fresh
        } else {
            cached?.let { DataResult.Success(it) } ?: fresh
        }
    }

    private companion object {
        const val PAGE_SIZE = 50
    }
}
