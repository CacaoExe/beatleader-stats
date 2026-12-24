package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * [PlayerRepository] в памяти. Ведёт себя как настоящий: кэш пуст, пока не вызван `refresh…`.
 *
 * @param remotePlayers игроки «на сервере».
 * @param remoteHistory история ранга «на сервере» по ID игрока.
 */
class FakePlayerRepository(
    remotePlayers: List<Player> = SampleData.players,
    private val remoteHistory: (playerId: String) -> List<RankHistoryPoint> = SampleData::rankHistory,
) : PlayerRepository {
    /** Если задана, все «сетевые» операции завершаются этой ошибкой. */
    var error: DataError? = null

    /** Подписки «на сервере» по ID игрока. У игрока без записи подписок нет. */
    val remoteFollowing = mutableMapOf<String, List<FollowedPlayer>>()

    /** Подписчики «на сервере» по ID игрока. У игрока без записи подписчиков нет. */
    val remoteFollowers = mutableMapOf<String, List<FollowedPlayer>>()

    /** ID игрока при каждом вызове [following]. */
    val followingRequests = mutableListOf<String>()

    /** ID игрока при каждом вызове [followers]. */
    val followersRequests = mutableListOf<String>()

    private val remote = remotePlayers.associateBy { it.id }.toMutableMap()
    private val cachedPlayers = MutableStateFlow<Map<String, Player>>(emptyMap())
    private val cachedHistory = MutableStateFlow<Map<String, List<RankHistoryPoint>>>(emptyMap())

    /** Добавляет или заменяет игрока «на сервере». В кэш он попадёт после [refreshPlayer]. */
    fun setRemotePlayer(player: Player) {
        remote[player.id] = player
    }

    override suspend fun search(query: String): DataResult<List<Player>> {
        error?.let { return DataResult.Failure(it) }
        val trimmed = query.trim()
        val found = if (trimmed.isEmpty()) emptyList() else remote.values.filter { it.name.contains(trimmed, true) }
        return DataResult.Success(found)
    }

    override suspend fun following(playerId: String): DataResult<List<FollowedPlayer>> {
        followingRequests += playerId
        error?.let { return DataResult.Failure(it) }
        return DataResult.Success(remoteFollowing[playerId].orEmpty())
    }

    override suspend fun followers(playerId: String): DataResult<List<FollowedPlayer>> {
        followersRequests += playerId
        error?.let { return DataResult.Failure(it) }
        return DataResult.Success(remoteFollowers[playerId].orEmpty())
    }

    /** Игроки «на сервере» по возрастанию ранга, страницами; с [country] — только этой страны. */
    override suspend fun topPlayers(country: String?, page: Int): DataResult<PlayerRankingPage> {
        error?.let { return DataResult.Failure(it) }
        val players = remote.values.filter { country == null || it.country.equals(country, ignoreCase = true) }
        val onPage = players.sortedBy { it.rank }
            .drop((page - 1) * PlayerRankingPage.PAGE_SIZE)
            .take(PlayerRankingPage.PAGE_SIZE)
        return DataResult.Success(PlayerRankingPage(players = onPage, total = players.size))
    }

    override fun observePlayer(id: String): Flow<Player?> = cachedPlayers.map { it[id] }.distinctUntilChanged()

    /** ID игрока при каждом реальном («сетевом») вызове [refreshPlayer]. */
    val refreshRequests = mutableListOf<String>()

    override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> {
        // Закэшированный профиль считается свежим всегда: время в фейке не идёт.
        if (!force && cachedPlayers.value.containsKey(id)) return DataResult.Success(Unit)
        refreshRequests += id
        val failure = error
        val player = remote[id]
        return when {
            failure != null -> DataResult.Failure(failure)
            player == null -> DataResult.Failure(DataError.NotFound)
            else -> {
                cachedPlayers.update { it + (id to player) }
                DataResult.Success(Unit)
            }
        }
    }

    override fun observeRankHistory(playerId: String): Flow<List<RankHistoryPoint>> =
        cachedHistory.map { it[playerId].orEmpty() }.distinctUntilChanged()

    override suspend fun refreshRankHistory(playerId: String, days: Int): DataResult<Unit> {
        error?.let { return DataResult.Failure(it) }
        val history = remoteHistory(playerId).sortedBy { it.timestamp }.takeLast(days)
        cachedHistory.update { it + (playerId to history) }
        return DataResult.Success(Unit)
    }
}
