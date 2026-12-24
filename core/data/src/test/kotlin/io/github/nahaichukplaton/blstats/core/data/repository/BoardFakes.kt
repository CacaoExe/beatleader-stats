package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.beatleader.ClanDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.LeaderboardPage
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapLeaderboardDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.PlayerAwardsDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import java.time.Instant
import kotlin.coroutines.ContinuationInterceptor

/** Запрос страницы лидерборда или клана, который дошёл до сети. */
internal data class PageRequest(
    val key: String,
    val page: Int,
    val count: Int,
    val country: String? = null,
    val sort: Enum<*>? = null,
    val search: String? = null,
)

internal class FakePlayerAwardsDataSource : PlayerAwardsDataSource {
    var badges: DataResult<List<Badge>> = DataResult.Success(emptyList())
    var achievements: DataResult<List<Achievement>> = DataResult.Success(emptyList())
    val badgeRequests = mutableListOf<String>()
    val achievementRequests = mutableListOf<String>()

    override suspend fun getPlayerBadges(playerId: String): DataResult<List<Badge>> {
        badgeRequests += playerId
        return badges
    }

    override suspend fun getPlayerAchievements(playerId: String): DataResult<List<Achievement>> {
        achievementRequests += playerId
        return achievements
    }
}

/** Лидерборд из [entries] с постраничной выдачей, как у сервера. Нет лидерборда в [boards] — `NotFound`. */
internal class FakeMapLeaderboardDataSource : MapLeaderboardDataSource {
    val boards = mutableMapOf<String, List<LeaderboardEntry>>()
    val requests = mutableListOf<PageRequest>()

    /** Если задана, все запросы завершаются этой ошибкой. */
    var error: DataError? = null

    override suspend fun getLeaderboard(
        id: String,
        page: Int,
        count: Int,
        country: String?,
    ): DataResult<LeaderboardPage> {
        requests += PageRequest(id, page, count, country)
        val all = boards[id]
        return when {
            error != null -> DataResult.Failure(checkNotNull(error))
            all == null -> DataResult.Failure(DataError.NotFound)
            else -> {
                val filtered = if (country == null) all else all.filter { it.player.country.equals(country, true) }
                DataResult.Success(
                    LeaderboardPage(
                        leaderboard = MapLeaderboard(id, testMap(), testDifficulty, totalPlays = filtered.size),
                        entries = Page(filtered.slice(page, count), page, count, filtered.size),
                    ),
                )
            }
        }
    }
}

internal class FakeClanDataSource : ClanDataSource {
    var clans: List<ClanSummary> = emptyList()
    val details = mutableMapOf<String, ClanDetails>()

    /** Пока не завершён, [getClan] с этим тегом не отвечает. */
    val clanGates = mutableMapOf<String, CompletableDeferred<Unit>>()

    /** Теги, запрос которых отменили, пока он ждал [clanGates]. */
    val cancelledClans = mutableListOf<String>()
    val members = mutableMapOf<String, List<Player>>()
    val maps = mutableMapOf<String, List<ClanMap>>()
    val history = mutableMapOf<Int, List<ClanHistoryPoint>>()
    var globalMap = GlobalMap(points = emptyList(), clans = emptyList())

    /** На каком диспетчере вызван [getGlobalMap]. */
    var globalMapDispatcher: ContinuationInterceptor? = null
        private set
    val requests = mutableListOf<PageRequest>()
    var error: DataError? = null

    override suspend fun getClans(
        sort: ClanSort,
        page: Int,
        count: Int,
        search: String?,
    ): DataResult<Page<ClanSummary>> {
        requests += PageRequest("clans", page, count, sort = sort, search = search)
        return error?.let { DataResult.Failure(it) }
            ?: DataResult.Success(Page(clans.slice(page, count), page, count, clans.size))
    }

    override suspend fun getClan(tag: String): DataResult<ClanDetails> {
        requests += PageRequest("clan:$tag", 1, 1)
        try {
            clanGates[tag]?.await()
        } catch (e: CancellationException) {
            cancelledClans += tag
            throw e
        }
        return error?.let { DataResult.Failure(it) }
            ?: details[tag]?.let { DataResult.Success(it) }
            ?: DataResult.Failure(DataError.NotFound)
    }

    override suspend fun getClanMembers(
        tag: String,
        sort: ClanMemberSort,
        page: Int,
        count: Int,
    ): DataResult<Page<Player>> {
        requests += PageRequest("members:$tag", page, count, sort = sort)
        val all = members[tag].orEmpty()
        return error?.let { DataResult.Failure(it) }
            ?: DataResult.Success(Page(all.slice(page, count), page, count, all.size))
    }

    override suspend fun getClanMaps(
        tag: String,
        sort: ClanMapSort,
        page: Int,
        count: Int,
    ): DataResult<Page<ClanMap>> {
        requests += PageRequest("maps:$tag", page, count, sort = sort)
        val all = maps[tag].orEmpty()
        return error?.let { DataResult.Failure(it) }
            ?: DataResult.Success(Page(all.slice(page, count), page, count, all.size))
    }

    override suspend fun getClanHistory(clanId: Int, count: Int): DataResult<List<ClanHistoryPoint>> {
        requests += PageRequest("history:$clanId", 1, count)
        return error?.let { DataResult.Failure(it) } ?: DataResult.Success(history[clanId].orEmpty())
    }

    override suspend fun getGlobalMap(): DataResult<GlobalMap> {
        globalMapDispatcher = currentCoroutineContext()[ContinuationInterceptor]
        return error?.let { DataResult.Failure(it) } ?: DataResult.Success(globalMap)
    }
}

private fun <T> List<T>.slice(page: Int, count: Int): List<T> = drop((page - 1) * count).take(count)

internal fun testPlayer(id: String, country: String = "FR", rank: Int = 1) = Player(
    id = id,
    name = "Player $id",
    avatarUrl = null,
    country = country,
    pp = 1000.0 - rank,
    rank = rank,
    countryRank = rank,
)

internal fun testEntry(scoreId: Long, country: String = "FR") = LeaderboardEntry(
    scoreId = scoreId,
    rank = scoreId.toInt(),
    player = testPlayer("p$scoreId", country, rank = scoreId.toInt()),
    accuracy = 0.9,
    pp = 300.0,
    fullCombo = false,
    missedNotes = 1,
    badCuts = 0,
    postedAt = Instant.ofEpochSecond(1_790_000_000 + scoreId),
)

internal fun testClan(id: Int) = ClanSummary(
    id = id,
    tag = "C$id",
    name = "Clan $id",
    color = "#ffffff",
    iconUrl = null,
    rank = id,
    pp = 1000.0,
    playersCount = 10,
    averageAccuracy = 0.9,
    capturedMapsCount = 5,
    rankedPoolPercentCaptured = 0.1,
    averageRank = 1234.5,
)

internal fun testClanMap(index: Int) = ClanMap(
    leaderboardId = "lb$index",
    map = testMap("%040d".format(index)),
    difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", 10.0, ranked = true),
    rank = 1,
    pp = ClanMapPp.Total(100.0),
    averageAccuracy = 0.9,
)
