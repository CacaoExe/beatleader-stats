package io.github.nahaichukplaton.blstats.core.data.repository

import android.database.SQLException
import androidx.paging.testing.asSnapshot
import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClan
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ClanRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var network: FakeClanDataSource
    private lateinit var playersNetwork: FakeBeatLeaderDataSource
    private val log = RecordingDataLog()
    private val clock = MutableClock()
    private val myProfile = DataStoreMyProfileRepository(InMemoryPreferences(), log)

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        network = FakeClanDataSource()
        playersNetwork = FakeBeatLeaderDataSource()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun TestScope.repository(
        profile: MyProfileRepository = myProfile,
        dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
        players: PlayerRepository = offlineFirstPlayers(),
    ): ClanRepository = NetworkClanRepository(
        network = network,
        players = players,
        myProfile = profile,
        log = log,
        ioDispatcher = dispatcher,
    )

    private fun offlineFirstPlayers() = OfflineFirstPlayerRepository(
        playersNetwork,
        database.playerDao(),
        database.rankHistoryDao(),
        CacheStampStore(database.cacheDao(), clock),
        log,
    )

    /** Профили из [profiles] без Room: её запросы идут в своих потоках, а здесь важен порядок событий. */
    private fun playersInMemory(vararg profiles: Pair<String, Flow<Player?>>): PlayerRepository {
        val byId = mapOf(*profiles)
        return object : PlayerRepository by offlineFirstPlayers() {
            override fun observePlayer(id: String): Flow<Player?> = byId.getValue(id)

            override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> = DataResult.Success(Unit)
        }
    }

    private fun member(id: String, vararg clanIds: Int, rank: Int = 1) =
        testPlayer(id, rank = rank).copy(clans = clanIds.map { Clan(it, "C$it", null) })

    private fun playerInClans(id: String, vararg clanIds: Int) {
        val clans = clanIds.map { Clan(it, "C$it", null) }
        playersNetwork.players[id] = DataResult.Success(testPlayer(id).copy(clans = clans))
    }

    private fun clansOnServer(vararg clanIds: Int) {
        clanIds.forEach { network.details["C$it"] = ClanDetails(testClan(it), description = "") }
    }

    private fun List<ClanSummary>.ids() = map { it.id }

    @Test
    fun `clan ranking is paged from the network`() = runTest {
        network.clans = (1..70).map(::testClan)

        val clans = repository().observeClans().asSnapshot { scrollTo(index = 69) }

        assertEquals((1..70).toList(), clans.map { it.id })
        assertEquals(listOf(1, 2, 3), network.requests.map { it.page }.distinct())
        assertEquals(setOf("clans"), network.requests.map { it.key }.toSet())
        assertEquals(setOf<Enum<*>?>(ClanSort.Captured), network.requests.map { it.sort }.toSet())
    }

    @Test
    fun `ranking sort and search reach every page`() = runTest {
        network.clans = (1..40).map(::testClan)

        repository().observeClans(ClanSort.Accuracy, search = "cat").asSnapshot { scrollTo(index = 39) }

        assertEquals(listOf(1, 2), network.requests.map { it.page }.distinct())
        assertEquals(setOf<Enum<*>?>(ClanSort.Accuracy), network.requests.map { it.sort }.toSet())
        assertEquals(setOf<String?>("cat"), network.requests.map { it.search }.toSet())
    }

    @Test
    fun `clan details come from the data source`() = runTest {
        val details = ClanDetails(testClan(1), description = "Cats")
        network.details["C1"] = details

        assertEquals(DataResult.Success(details), repository().getClan("C1"))
        assertEquals(DataResult.Failure(DataError.NotFound), repository().getClan("nope"))
    }

    @Test
    fun `members are paged under the clan tag`() = runTest {
        network.members["C1"] = (1..40).map { testPlayer("m$it", rank = it) }

        val members = repository().observeMembers("C1", ClanMemberSort.Accuracy).asSnapshot { scrollTo(index = 39) }

        assertEquals(40, members.size)
        assertEquals("m1", members.first().id)
        assertEquals(setOf("members:C1"), network.requests.map { it.key }.toSet())
        assertEquals(setOf<Enum<*>?>(ClanMemberSort.Accuracy), network.requests.map { it.sort }.toSet())
    }

    @Test
    fun `maps are paged under the clan tag`() = runTest {
        network.maps["C1"] = (1..35).map(::testClanMap)

        val maps = repository().observeMaps("C1", ClanMapSort.EasiestToLose).asSnapshot { scrollTo(index = 34) }

        assertEquals((1..35).map { "lb$it" }, maps.map { it.leaderboardId })
        assertEquals(setOf("maps:C1"), network.requests.map { it.key }.toSet())
        assertEquals(setOf<Enum<*>?>(ClanMapSort.EasiestToLose), network.requests.map { it.sort }.toSet())
    }

    @Test
    fun `history is requested by the numeric id`() = runTest {
        val points = listOf(ClanHistoryPoint(Instant.ofEpochSecond(1_797_811_385), 483_219.66, 209, 0.0524))
        network.history[57340] = points

        assertEquals(DataResult.Success(points), repository().getHistory(57340))
        assertEquals(PageRequest("history:57340", 1, 50), network.requests.single())
    }

    @Test
    fun `global map is loaded on the io dispatcher`() = runTest {
        network.globalMap = GlobalMap(emptyList(), listOf(GlobalMapClan(1, "C1", null, 1.0, 2.0)))
        val io = StandardTestDispatcher(testScheduler)

        val result = repository(dispatcher = io).getGlobalMap()

        assertEquals(DataResult.Success(network.globalMap), result)
        assertSame(io, network.globalMapDispatcher)
    }

    @Test
    fun `global map failure is returned`() = runTest {
        network.error = DataError.Network

        assertEquals(DataResult.Failure(DataError.Network), repository().getGlobalMap())
    }

    @Test
    fun `my clans are empty without a pinned profile`() = runTest {
        assertEquals(emptyList<ClanSummary>(), repository().observeMyClans().first())
        assertTrue(playersNetwork.playerRequests.isEmpty())
    }

    @Test
    fun `my clans are empty for a player without clans`() = runTest {
        myProfile.setMyPlayerId("p1")
        playerInClans("p1")

        assertEquals(emptyList<ClanSummary>(), repository().observeMyClans().first())
        assertTrue(network.requests.isEmpty())
    }

    @Test
    fun `my clans keep the profile order`() = runTest {
        myProfile.setMyPlayerId("p1")
        playerInClans("p1", 3, 1, 2)
        clansOnServer(1, 2, 3)

        assertEquals(listOf(3, 1, 2), repository().observeMyClans().first().ids())
    }

    @Test
    fun `one failed clan does not hide the others`() = runTest {
        myProfile.setMyPlayerId("p1")
        playerInClans("p1", 1, 2, 3)
        clansOnServer(1, 3)

        assertEquals(listOf(1, 3), repository().observeMyClans().first().ids())
    }

    @Test
    fun `cached clans are used when the profile cannot be refreshed`() = runTest {
        myProfile.setMyPlayerId("p1")
        playerInClans("p1", 1)
        clansOnServer(1)
        repository().observeMyClans().first()
        playersNetwork.players["p1"] = DataResult.Failure(DataError.Network)
        // Профиль устарел: его снова просят из сети, но он не приходит.
        clock.advance(11.minutes)

        assertEquals(listOf(1), repository().observeMyClans().first().ids())
        assertEquals(listOf("p1", "p1"), playersNetwork.playerRequests)
    }

    @Test
    fun `my clans are empty when the profile was never loaded`() = runTest {
        myProfile.setMyPlayerId("p1")

        assertEquals(emptyList<ClanSummary>(), repository().observeMyClans().first())
    }

    @Test
    fun `my clans follow the pinned profile`() = runTest {
        playerInClans("p1", 1)
        playerInClans("p2", 2)
        clansOnServer(1, 2)
        myProfile.setMyPlayerId("p1")

        repository().observeMyClans().test {
            assertEquals(listOf(1), awaitItem().ids())
            myProfile.setMyPlayerId("p2")
            assertEquals(emptyList<Int>(), awaitItem().ids())
            assertEquals(listOf(2), awaitItem().ids())
            myProfile.setMyPlayerId(null)
            assertEquals(emptyList<Int>(), awaitItem().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `clans of the old profile disappear before the new ones are loaded`() = runTest {
        clansOnServer(1, 2)
        network.clanGates["C2"] = CompletableDeferred()
        myProfile.setMyPlayerId("p1")
        val players = playersInMemory("p1" to flowOf(member("p1", 1)), "p2" to flowOf(member("p2", 2)))

        repository(players = players).observeMyClans().test {
            assertEquals(listOf(1), awaitItem().ids())

            myProfile.setMyPlayerId("p2")
            runCurrent()
            assertEquals(emptyList<Int>(), awaitItem().ids())
            expectNoEvents()

            network.clanGates.getValue("C2").complete(Unit)
            assertEquals(listOf(2), awaitItem().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nothing is emitted before the first load`() = runTest {
        clansOnServer(1)
        network.clanGates["C1"] = CompletableDeferred()
        myProfile.setMyPlayerId("p1")

        repository(players = playersInMemory("p1" to flowOf(member("p1", 1)))).observeMyClans().test {
            runCurrent()
            expectNoEvents()

            network.clanGates.getValue("C1").complete(Unit)
            assertEquals(listOf(1), awaitItem().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a changed profile cancels the clans that are still loading`() = runTest {
        clansOnServer(1, 2)
        network.clanGates["C1"] = CompletableDeferred()
        myProfile.setMyPlayerId("p1")
        val players = playersInMemory("p1" to flowOf(member("p1", 1)), "p2" to flowOf(member("p2", 2)))

        repository(players = players).observeMyClans().test {
            runCurrent()
            assertEquals(listOf("clan:C1"), network.requests.map { it.key })

            myProfile.setMyPlayerId("p2")
            runCurrent()

            assertEquals(listOf("C1"), network.cancelledClans)
            assertEquals(listOf(2), expectMostRecentItem().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a stored profile with the same clans does not load them again`() = runTest {
        clansOnServer(1, 2)
        myProfile.setMyPlayerId("p1")
        val profile = MutableStateFlow<Player?>(member("p1", 1, rank = 10))

        repository(players = playersInMemory("p1" to profile)).observeMyClans().test {
            assertEquals(listOf(1), awaitItem().ids())

            profile.value = member("p1", 1, rank = 9)
            runCurrent()
            expectNoEvents()
            assertEquals(listOf("clan:C1"), network.requests.map { it.key })

            profile.value = member("p1", 1, 2, rank = 9)
            assertEquals(listOf(1, 2), awaitItem().ids())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a database failure gives no clans and is logged`() = runTest {
        myProfile.setMyPlayerId("p1")
        val players = playersInMemory("p1" to flow { throw SQLException("disk I/O error") })

        assertEquals(emptyList<ClanSummary>(), repository(players = players).observeMyClans().first())
        assertTrue(log.warnings.single().second is SQLException)
    }

    @Test
    fun `unreadable storage gives no clans and is logged`() = runTest {
        val broken = object : MyProfileRepository {
            override val myPlayerId: Flow<String?> = flow { throw IOException("unreadable") }

            override suspend fun setMyPlayerId(playerId: String?) = Unit
        }

        assertEquals(emptyList<ClanSummary>(), repository(profile = broken).observeMyClans().first())
        assertEquals(1, log.warnings.size)
    }
}
