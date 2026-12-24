package io.github.nahaichukplaton.blstats.feature.search

import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Запоминает запросы и умеет задерживать ответ, остальное делегирует [delegate]. */
internal class RecordingPlayerRepository(
    private val delegate: PlayerRepository,
) : PlayerRepository by delegate {
    val queries = mutableListOf<String>()
    val followingRequests = mutableListOf<String>()
    var topPlayersRequests = 0
    val topPlayersCountries = mutableListOf<String?>()
    val topPlayersPages = mutableListOf<Int>()
    var refreshGate: CompletableDeferred<Unit>? = null
    var searchDelayMillis: (query: String) -> Long = { 0 }

    /** Сколько виртуальных миллисекунд ответ рейтинга для страны висит до выдачи. */
    var topPlayersDelayMillis: (country: String?) -> Long = { 0 }

    /** Страны, запрос рейтинга которых отменили, не дождавшись ответа. */
    val cancelledTopPlayers = mutableListOf<String?>()

    /** Профиля как будто нет в кэше. */
    var forgetCache = false

    override fun observePlayer(id: String): Flow<Player?> =
        if (forgetCache) flowOf(null) else delegate.observePlayer(id)

    override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> {
        refreshGate?.await()
        return delegate.refreshPlayer(id, force)
    }

    override suspend fun search(query: String): DataResult<List<Player>> {
        queries += query
        delay(searchDelayMillis(query))
        return delegate.search(query)
    }

    override suspend fun following(playerId: String): DataResult<List<FollowedPlayer>> {
        followingRequests += playerId
        return delegate.following(playerId)
    }

    override suspend fun topPlayers(country: String?, page: Int): DataResult<PlayerRankingPage> {
        topPlayersRequests++
        topPlayersCountries += country
        topPlayersPages += page
        try {
            delay(topPlayersDelayMillis(country))
        } catch (e: CancellationException) {
            cancelledTopPlayers += country
            throw e
        }
        return delegate.topPlayers(country, page)
    }
}
