package io.github.nahaichukplaton.blstats.core.data.repository

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.network.Page
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
class OfflineFirstPlayerRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var network: FakeBeatLeaderDataSource
    private lateinit var clock: MutableClock
    private lateinit var repository: PlayerRepository
    private val log = RecordingDataLog()

    private val player = Player(
        id = "76561190000000001",
        name = "Alice",
        avatarUrl = "https://example.com/a.png",
        country = "UA",
        pp = 8952.285,
        rank = 8960,
        countryRank = 41,
        clans = listOf(Clan(1, "UKR", "#ffdd00"), Clan(2, "BSUA", null)),
        stats = PlayerStats(
            accPp = 7116.783,
            passPp = 934.324,
            techPp = 901.184,
            lastWeekPp = 8932.887,
            lastWeekRank = 8974,
            lastWeekCountryRank = 41,
            averageRankedAccuracy = 0.8344,
            topPp = 356.37,
            totalPlayCount = 148,
            rankedPlayCount = 135,
        ),
    )

    private fun historyPoint(day: Long, rank: Int = 9000) = RankHistoryPoint(
        timestamp = Instant.ofEpochSecond(1_794_000_000 + day * 86_400),
        pp = 8000.0 + day,
        rank = rank,
        countryRank = 40,
        averageRankedAccuracy = 0.83,
    )

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        network = FakeBeatLeaderDataSource()
        clock = MutableClock()
        repository = OfflineFirstPlayerRepository(
            network,
            database.playerDao(),
            database.rankHistoryDao(),
            CacheStampStore(database.cacheDao(), clock),
            log,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    // region Профиль

    @Test
    fun `top players pass the country and the page to the network and return the size of the ranking`() = runTest {
        network.topPlayers = DataResult.Success(Page(listOf(player), page = 3, itemsPerPage = 50, total = 8_555))

        assertEquals(DataResult.Success(PlayerRankingPage(listOf(player), 8_555)), repository.topPlayers("FR", 3))
        repository.topPlayers(null)

        assertEquals(
            listOf(TopPlayersRequest(3, 50, "FR"), TopPlayersRequest(1, 50, null)),
            network.topPlayersRequests,
        )
    }

    @Test
    fun `player is absent until refreshed and then comes from the database`() = runTest {
        network.players[player.id] = DataResult.Success(player)

        repository.observePlayer(player.id).test {
            assertNull(awaitItem())

            assertEquals(DataResult.Success(Unit), repository.refreshPlayer(player.id))

            assertEquals(player, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `second refresh replaces values and clans`() = runTest {
        network.players[player.id] = DataResult.Success(player)
        repository.refreshPlayer(player.id)
        val updated = player.copy(pp = 9100.0, rank = 8000, clans = listOf(Clan(9, "NEW", null)))
        network.players[player.id] = DataResult.Success(updated)

        repository.refreshPlayer(player.id)

        assertEquals(updated, repository.observePlayer(player.id).first())
    }

    @Test
    fun `network error is returned and cached player stays`() = runTest {
        network.players[player.id] = DataResult.Success(player)
        repository.refreshPlayer(player.id)
        network.players[player.id] = DataResult.Failure(DataError.Network)

        val result = repository.refreshPlayer(player.id)

        assertEquals(DataResult.Failure(DataError.Network), result)
        assertEquals(player, repository.observePlayer(player.id).first())
    }

    @Test
    fun `unknown player is NotFound and nothing is cached`() = runTest {
        val result = repository.refreshPlayer("no-such-id")

        assertEquals(DataResult.Failure(DataError.NotFound), result)
        assertNull(repository.observePlayer("no-such-id").first())
    }

    @Test
    fun `player requested by a short id is observable by that id and by the main id`() = runTest {
        // На запрос по короткому Oculus ID API отвечает игроком с основным ID.
        network.players["1"] = DataResult.Success(player)

        repository.refreshPlayer("1")

        assertEquals(player, repository.observePlayer("1").first())
        assertEquals(player, repository.observePlayer(player.id).first())
    }

    @Test
    fun `fresh profile is not requested again unless forced`() = runTest {
        network.players[player.id] = DataResult.Success(player)
        repository.refreshPlayer(player.id)
        val countBefore = network.playerRequests.size

        clock.advance(9.minutes)
        assertEquals(DataResult.Success(Unit), repository.refreshPlayer(player.id, force = false))
        assertEquals(countBefore, network.playerRequests.size)

        repository.refreshPlayer(player.id)
        assertEquals(countBefore + 1, network.playerRequests.size)
    }

    @Test
    fun `profile older than ten minutes is requested again`() = runTest {
        network.players[player.id] = DataResult.Success(player)
        repository.refreshPlayer(player.id, force = false)

        clock.advance(10.minutes)
        repository.refreshPlayer(player.id, force = false)

        assertEquals(2, network.playerRequests.size)
    }

    @Test
    fun `failed refresh does not make the profile fresh`() = runTest {
        network.players[player.id] = DataResult.Failure(DataError.Network)
        repository.refreshPlayer(player.id, force = false)
        network.players[player.id] = DataResult.Success(player)

        repository.refreshPlayer(player.id, force = false)

        assertEquals(2, network.playerRequests.size)
        assertEquals(player, repository.observePlayer(player.id).first())
    }

    // endregion

    // region Поиск

    @Test
    fun `search returns players from the network without caching them`() = runTest {
        network.searchResult = DataResult.Success(Page(listOf(player), page = 1, itemsPerPage = 50, total = 1))

        val result = repository.search("  ali ")

        assertEquals(DataResult.Success(listOf(player)), result)
        assertEquals(listOf("ali"), network.searchQueries)
        assertNull(repository.observePlayer(player.id).first())
    }

    @Test
    fun `blank query gives an empty list without a network request`() = runTest {
        assertEquals(DataResult.Success(emptyList<Player>()), repository.search("   "))
        assertEquals(emptyList<String>(), network.searchQueries)
    }

    @Test
    fun `search error is returned`() = runTest {
        network.searchResult = DataResult.Failure(DataError.RateLimited())

        assertEquals(DataResult.Failure(DataError.RateLimited()), repository.search("ali"))
    }

    // endregion

    // region Подписки

    @Test
    fun `following comes from the network for the requested player`() = runTest {
        val followed = FollowedPlayer(id = "76561190000000002", name = "Bob", avatarUrl = null, mutual = true)
        network.following[player.id] = DataResult.Success(listOf(followed))

        assertEquals(DataResult.Success(listOf(followed)), repository.following(player.id))
        assertEquals(listOf(player.id), network.followingRequests)
    }

    @Test
    fun `following error is returned`() = runTest {
        network.following[player.id] = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Failure(DataError.Network), repository.following(player.id))
    }

    @Test
    fun `followers come from the network for the requested player`() = runTest {
        val follower = FollowedPlayer(id = "76561190000000003", name = "Carol", avatarUrl = null, mutual = false)
        network.followers[player.id] = DataResult.Success(listOf(follower))

        assertEquals(DataResult.Success(listOf(follower)), repository.followers(player.id))
        assertEquals(listOf(player.id), network.followersRequests)
    }

    @Test
    fun `followers error is returned`() = runTest {
        network.followers[player.id] = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Failure(DataError.Network), repository.followers(player.id))
    }

    // endregion

    // region Глобальный рейтинг

    @Test
    fun `top players error is returned`() = runTest {
        network.topPlayers = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Failure(DataError.Network), repository.topPlayers(null))
    }

    // endregion

    // region История ранга

    @Test
    fun `history is empty until refreshed and then ordered from old to new`() = runTest {
        val points = listOf(historyPoint(0), historyPoint(1), historyPoint(2))
        network.history[player.id] = DataResult.Success(points)

        repository.observeRankHistory(player.id).test {
            assertEquals(emptyList<RankHistoryPoint>(), awaitItem())

            assertEquals(DataResult.Success(Unit), repository.refreshRankHistory(player.id, days = 3))

            assertEquals(points, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(player.id to 3), network.historyRequests)
    }

    @Test
    fun `history refresh replaces previously cached points`() = runTest {
        network.history[player.id] = DataResult.Success(listOf(historyPoint(0), historyPoint(1)))
        repository.refreshRankHistory(player.id)
        network.history[player.id] = DataResult.Success(listOf(historyPoint(5, rank = 1)))

        repository.refreshRankHistory(player.id)

        assertEquals(listOf(historyPoint(5, rank = 1)), repository.observeRankHistory(player.id).first())
    }

    @Test
    fun `history refresh uses the default number of days`() = runTest {
        network.history[player.id] = DataResult.Success(emptyList())

        repository.refreshRankHistory(player.id)

        assertEquals(listOf(player.id to PlayerRepository.DEFAULT_HISTORY_DAYS), network.historyRequests)
    }

    @Test
    fun `history error is returned and cached points stay`() = runTest {
        network.history[player.id] = DataResult.Success(listOf(historyPoint(0)))
        repository.refreshRankHistory(player.id)
        network.history[player.id] = DataResult.Failure(DataError.Network)

        val result = repository.refreshRankHistory(player.id)

        assertEquals(DataResult.Failure(DataError.Network), result)
        assertEquals(listOf(historyPoint(0)), repository.observeRankHistory(player.id).first())
    }

    // endregion

    @Test
    fun `a storage failure while refreshing the player is a Failure and not an exception`() = runTest {
        network.players[player.id] = DataResult.Success(player)
        database.failWritesTo("players")

        val result = repository.refreshPlayer(player.id)

        assertTrue("result is $result", (result as DataResult.Failure).error is DataError.Unknown)
        assertEquals(1, log.warnings.size)
    }

    @Test
    fun `a storage failure while storing the rank history is a Failure`() = runTest {
        network.history[player.id] = DataResult.Success(listOf(historyPoint(1)))
        database.failWritesTo("rank_history")

        val result = repository.refreshRankHistory(player.id, days = 30)

        assertTrue("result is $result", (result as DataResult.Failure).error is DataError.Unknown)
    }
}
