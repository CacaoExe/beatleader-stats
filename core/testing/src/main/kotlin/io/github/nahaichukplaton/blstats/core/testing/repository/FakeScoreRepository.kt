package io.github.nahaichukplaton.blstats.core.testing.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.CachedScoreOnMap
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * [ScoreRepository] в памяти: весь список отдаётся одной страницей.
 *
 * @param scoreStats скорстаты по ID скора; `null` — для скора их нет.
 */
class FakeScoreRepository(
    private val scores: List<Score> = SampleData.scores,
    private val scoreStats: (scoreId: Long) -> ScoreStats? = SampleData::scoreStats,
) : ScoreRepository {
    /** Если задана, все методы, кроме [observeScores], завершаются этой ошибкой. */
    var error: DataError? = null

    override fun observeScores(playerId: String, sort: ScoreSort, search: String?): Flow<PagingData<Score>> {
        val own = scores.filter { it.playerId == playerId && (search == null || it.matches(search)) }
        val sorted = when (sort) {
            ScoreSort.Top -> own.sortedByDescending { it.pp }
            ScoreSort.Recent -> own.sortedByDescending { it.postedAt }
            ScoreSort.Accuracy -> own.sortedByDescending { it.accuracy }
            // Нет звёзд (нерейтинговая карта) — в конце.
            ScoreSort.Stars -> own.sortedWith(compareBy(nullsLast(reverseOrder<Double>())) { it.difficulty.stars })
            ScoreSort.Rank -> own.sortedBy { it.rank }
            ScoreSort.Mistakes -> own.sortedByDescending { it.mistakes }
            ScoreSort.Pauses -> own.sortedByDescending { it.pauses }
        }
        return flowOf(PagingData.from(sorted))
    }

    /** Сколько раз [getTopScores] дошёл до «сети» (по ID игрока). */
    val topRequests = mutableListOf<String>()

    /** Сколько раз [getScoreOnMap] дошёл до «сети». */
    val scoreOnMapRequests = mutableListOf<Pair<String, LeaderboardKey>>()

    // «Кэш»: считается свежим всегда, время в фейке не идёт.
    private val cachedTops = mutableMapOf<Pair<String, Int>, List<Score>>()
    private val cachedOnMap = mutableMapOf<Pair<String, LeaderboardKey>, Score?>()

    override suspend fun getTopScores(playerId: String, count: Int, force: Boolean): DataResult<List<Score>> {
        val limit = count.coerceIn(1, ScoreRepository.MAX_TOP_SCORES)
        cachedTops[playerId to limit]?.takeIf { !force }?.let { return DataResult.Success(it) }
        topRequests += playerId
        return failureOr {
            val top = scores.filter { it.playerId == playerId }.sortedByDescending { it.pp }.take(limit)
            cachedTops[playerId to limit] = top
            DataResult.Success(top)
        }
    }

    override suspend fun getCachedTopScores(playerId: String, count: Int): List<Score>? =
        cachedTops[playerId to count.coerceIn(1, ScoreRepository.MAX_TOP_SCORES)]

    override suspend fun getCachedScoreOnMap(playerId: String, key: LeaderboardKey): CachedScoreOnMap {
        val id = playerId to key
        return when {
            id !in cachedOnMap -> CachedScoreOnMap.Unknown
            else -> cachedOnMap[id]?.let { CachedScoreOnMap.Played(it) } ?: CachedScoreOnMap.NotPlayed
        }
    }

    override suspend fun getLatestScore(playerId: String): Score? =
        scores.filter { it.playerId == playerId }.maxByOrNull { it.postedAt }

    override suspend fun getScore(scoreId: Long): DataResult<Score> =
        failureOr { scores.firstOrNull { it.id == scoreId }.orNotFound() }

    override suspend fun getScoreStats(scoreId: Long): DataResult<ScoreStats> =
        failureOr { scoreStats(scoreId).orNotFound() }

    private inline fun <T> failureOr(block: () -> DataResult<T>): DataResult<T> =
        error?.let { DataResult.Failure(it) } ?: block()

    override suspend fun getScoreOnMap(playerId: String, key: LeaderboardKey, force: Boolean): DataResult<Score?> {
        val id = playerId to key
        if (!force && id in cachedOnMap) return DataResult.Success(cachedOnMap[id])
        scoreOnMapRequests += id
        return failureOr {
            val score = scores.firstOrNull { it.playerId == playerId && it.key == key }
            cachedOnMap[id] = score
            DataResult.Success(score)
        }
    }
}

private fun Score.matches(query: String): Boolean =
    listOf(map.name, map.author, map.mapper).any { it.contains(query, ignoreCase = true) }

private fun <T : Any> T?.orNotFound(): DataResult<T> =
    if (this == null) DataResult.Failure(DataError.NotFound) else DataResult.Success(this)
