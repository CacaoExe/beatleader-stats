package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.data.di.IoDispatcher
import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.database.FollowedActivityStore
import io.github.nahaichukplaton.blstats.core.database.dao.PlayerDao
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedScoreRow
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.database.mapper.toClanEntities
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

/**
 * [FollowedActivityRepository] поверх Room и BeatLeader.
 *
 * Эндпоинты сайта для подписок требуют входа, поэтому всё собирается из публичных: список подписок,
 * а затем скоры и профиль каждого подписанного игрока. Берутся только первые
 * [BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT] подписок: на каждую уходит свой запрос.
 *
 * Время последнего успешного обновления ленты и рейтинга хранит [FollowedRefreshTimes]; обновление
 * с ошибкой `error != null` его не трогает.
 */
internal class OfflineFirstFollowedActivityRepository @Inject constructor(
    private val network: BeatLeaderDataSource,
    private val store: FollowedActivityStore,
    private val playerDao: PlayerDao,
    private val refreshTimes: FollowedRefreshTimes,
    private val log: DataLog,
    @IoDispatcher private val dispatcher: CoroutineDispatcher,
) : FollowedActivityRepository {
    override fun observeScores(ownerId: String): Flow<List<FollowedScore>> =
        store.observeScores(ownerId).map { rows -> rows.map { it.toFollowedScore() } }

    override fun observeRanking(ownerId: String): Flow<List<Player>> =
        store.observeRanking(ownerId).map { players -> players.map { it.toModel() } }

    override suspend fun isScoresFresh(ownerId: String): Boolean =
        refreshTimes.isFresh(ownerId, FollowedRefreshKind.Scores)

    override suspend fun isRankingFresh(ownerId: String): Boolean =
        refreshTimes.isFresh(ownerId, FollowedRefreshKind.Ranking)

    override fun refreshScores(ownerId: String): Flow<FollowedLoadProgress> =
        refresh(ownerId, FollowedRefreshKind.Scores, includeOwner = false) { playerId -> loadScores(ownerId, playerId) }

    override fun refreshRanking(ownerId: String): Flow<FollowedLoadProgress> =
        refresh(ownerId, FollowedRefreshKind.Ranking, includeOwner = true) { playerId -> loadProfile(playerId) }

    private suspend fun loadScores(ownerId: String, playerId: String): DataResult<Unit> =
        network.getPlayerScores(playerId, ScoreSort.Recent, page = 1, count = SCORES_PER_PLAYER).map { page ->
            store.replaceFeedOf(ownerId, playerId, page.items.take(SCORES_PER_PLAYER))
        }

    private suspend fun loadProfile(playerId: String): DataResult<Unit> = network.getPlayer(playerId).map { player ->
        playerDao.upsertPlayer(player.toEntity(), player.toClanEntities(), requestedId = playerId)
    }

    private fun refresh(
        ownerId: String,
        kind: FollowedRefreshKind,
        includeOwner: Boolean,
        load: suspend (playerId: String) -> DataResult<Unit>,
    ): Flow<FollowedLoadProgress> = channelFlow {
        val following = when (val result = network.getFollowingLimited(ownerId)) {
            is DataResult.Success -> result.data
            is DataResult.Failure -> {
                send(FollowedLoadProgress(loaded = 0, failed = 0, total = 0, error = result.error))
                return@channelFlow
            }
        }
        val stored = log.guardStorage("store the followed players") {
            store.replaceFollowing(ownerId, following)
            DataResult.Success(Unit)
        }
        if (stored is DataResult.Failure) {
            send(FollowedLoadProgress(loaded = 0, failed = 0, total = 0, error = stored.error))
            return@channelFlow
        }
        val followingIds = following.map { it.id }
        val targets = if (includeOwner) listOf(ownerId) + followingIds.filter { it != ownerId } else followingIds
        send(FollowedLoadProgress(loaded = 0, failed = 0, total = targets.size))
        if (targets.isEmpty()) {
            refreshTimes.markRefreshed(ownerId, kind)
            return@channelFlow
        }

        val results = Channel<DataResult<Unit>>(Channel.UNLIMITED)
        val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
        var totalFailed = 0
        coroutineScope {
            targets.forEach { playerId ->
                launch {
                    val result = semaphore.withPermit {
                        log.guardStorage("refresh a followed player") { load(playerId) }
                    }
                    results.send(result)
                }
            }
            var loaded = 0
            var failed = 0
            var lastError: DataError? = null
            repeat(targets.size) {
                when (val result = results.receive()) {
                    is DataResult.Success -> loaded++
                    is DataResult.Failure -> {
                        failed++
                        lastError = result.error
                    }
                }
                val allFailed = loaded == 0 && failed == targets.size
                totalFailed = failed
                send(FollowedLoadProgress(loaded, failed, targets.size, error = if (allFailed) lastError else null))
            }
        }
        // Время обновляют, только если неудач не больше пятой части запросов.
        if (totalFailed * MAX_FAILED_SHARE_DENOMINATOR <= targets.size) refreshTimes.markRefreshed(ownerId, kind)
    }.flowOn(dispatcher)

    private companion object {
        const val MAX_CONCURRENT_REQUESTS = 6

        /**
         * Допустимая доля неудачных запросов, обратная величина: 5 значит 20%. Если неудач строго больше
         * (`failed * 5 > total`), время обновления не ставится. При лимите API или обрыве сети часть данных
         * не пришла, и следующее открытие экрана должно её догрузить, а не ждать окончания TTL.
         */
        const val MAX_FAILED_SHARE_DENOMINATOR = 5
        const val SCORES_PER_PLAYER = 5
    }
}

private fun FollowedScoreRow.toFollowedScore() = FollowedScore(
    score = ScoreWithMap(score, map).toModel(),
    player = FollowedPlayer(
        id = score.playerId,
        name = authorName,
        avatarUrl = authorAvatarUrl,
        mutual = authorMutual,
    ),
)
