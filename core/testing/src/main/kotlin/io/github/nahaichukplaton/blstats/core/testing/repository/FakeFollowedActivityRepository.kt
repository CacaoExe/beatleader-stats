package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.data.repository.FollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * [FollowedActivityRepository] в памяти. Данные и ход обновления задаёт тест.
 *
 * Данные [observeScores] и [observeRanking] меняются через [setScores] и [setRanking], как будто их
 * записало обновление. Прогресс обновления тест подставляет в [scoresRefresh] и [rankingRefresh]
 * (например, `MutableSharedFlow`), по умолчанию обновление сразу завершается без подписок.
 * Свежесть данных задают [freshScores] и [freshRanking]: по умолчанию данные несвежие.
 */
class FakeFollowedActivityRepository : FollowedActivityRepository {
    /** Поток прогресса для [refreshScores] по ID владельца. */
    var scoresRefresh: (ownerId: String) -> Flow<FollowedLoadProgress> = { flowOf(EMPTY_PROGRESS) }

    /** Поток прогресса для [refreshRanking] по ID владельца. */
    var rankingRefresh: (ownerId: String) -> Flow<FollowedLoadProgress> = { flowOf(EMPTY_PROGRESS) }

    /** Владельцы, чья лента сейчас «свежая» ([isScoresFresh]); по умолчанию пусто. */
    val freshScores = mutableSetOf<String>()

    /** Владельцы, чей рейтинг сейчас «свежий» ([isRankingFresh]); по умолчанию пусто. */
    val freshRanking = mutableSetOf<String>()

    /** ID владельца при каждом вызове [refreshScores]. */
    val scoresRefreshRequests = mutableListOf<String>()

    /** ID владельца при каждом вызове [refreshRanking]. */
    val rankingRefreshRequests = mutableListOf<String>()

    private val scores = MutableStateFlow<Map<String, List<FollowedScore>>>(emptyMap())
    private val ranking = MutableStateFlow<Map<String, List<Player>>>(emptyMap())

    fun setScores(ownerId: String, value: List<FollowedScore>) = scores.update { it + (ownerId to value) }

    fun setRanking(ownerId: String, value: List<Player>) = ranking.update { it + (ownerId to value) }

    override fun observeScores(ownerId: String): Flow<List<FollowedScore>> =
        scores.map { it[ownerId].orEmpty() }.distinctUntilChanged()

    override fun observeRanking(ownerId: String): Flow<List<Player>> =
        ranking.map { it[ownerId].orEmpty() }.distinctUntilChanged()

    /** Если задан, [isScoresFresh] отвечает только после завершения этого `CompletableDeferred`. */
    var scoresFreshGate: CompletableDeferred<Unit>? = null

    override suspend fun isScoresFresh(ownerId: String): Boolean {
        scoresFreshGate?.await()
        return ownerId in freshScores
    }

    override suspend fun isRankingFresh(ownerId: String): Boolean = ownerId in freshRanking

    override fun refreshScores(ownerId: String): Flow<FollowedLoadProgress> {
        scoresRefreshRequests += ownerId
        return scoresRefresh(ownerId)
    }

    override fun refreshRanking(ownerId: String): Flow<FollowedLoadProgress> {
        rankingRefreshRequests += ownerId
        return rankingRefresh(ownerId)
    }

    private companion object {
        val EMPTY_PROGRESS = FollowedLoadProgress(loaded = 0, failed = 0, total = 0)
    }
}
