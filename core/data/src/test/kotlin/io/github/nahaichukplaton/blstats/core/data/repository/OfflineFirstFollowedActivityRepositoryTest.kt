package io.github.nahaichukplaton.blstats.core.data.repository

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.FollowedActivityStore
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OfflineFirstFollowedActivityRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var network: FakeBeatLeaderDataSource

    private val owner = "owner"

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        network = FakeBeatLeaderDataSource()
    }

    @After
    fun tearDown() = database.close()

    private val clock = MutableClock()
    private val preferences = InMemoryPreferences()

    private fun TestScope.repository() = OfflineFirstFollowedActivityRepository(
        network = network,
        store = FollowedActivityStore(database),
        playerDao = database.playerDao(),
        refreshTimes = FollowedRefreshTimes(preferences, clock),
        log = RecordingDataLog(),
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun follow(vararg ids: String) {
        network.following[owner] = DataResult.Success(ids.map { FollowedPlayer(it, "Name $it", null, mutual = false) })
    }

    private fun scoresOf(playerId: String, vararg ids: Long) {
        val scores = ids.map { testScore(it, playerId) }
        network.scoresByPlayer[playerId] = DataResult.Success(Page(scores, 1, 5, scores.size))
    }

    private fun profile(id: String, pp: Double) {
        network.players[id] = DataResult.Success(testPlayer(id, pp))
    }

    @Test
    fun `refreshScores requests five recent scores of every followed player in order`() = runTest {
        follow("a", "b", "c")

        repository().refreshScores(owner).toList()

        assertEquals(listOf("a", "b", "c"), network.scoresRequests.map { it.playerId })
        assertTrue(network.scoresRequests.all { it.sort == ScoreSort.Recent && it.page == 1 && it.count == 5 })
    }

    @Test
    fun `refreshScores reports progress one player at a time and stores the scores`() = runTest {
        follow("a", "b")
        scoresOf("a", 1, 2)
        scoresOf("b", 3)

        val progress = repository().refreshScores(owner).toList()

        assertEquals(
            listOf(
                FollowedLoadProgress(0, 0, 2),
                FollowedLoadProgress(1, 0, 2),
                FollowedLoadProgress(2, 0, 2),
            ),
            progress,
        )
        assertTrue(progress.last().isDone)
        assertFalse(progress.first().isDone)
        val feed = repository().observeScores(owner).first()
        assertEquals(setOf(1L, 2L, 3L), feed.map { it.score.id }.toSet())
        assertEquals("Name b", feed.first { it.score.id == 3L }.player.name)
    }

    @Test
    fun `scores of a player appear in the database before the refresh ends`() = runTest {
        follow("a", "b")
        scoresOf("a", 1)
        scoresOf("b", 2)
        val gateB = CompletableDeferred<Unit>()
        network.playerScoresGates["b"] = gateB
        val repository = repository()

        repository.refreshScores(owner).test {
            assertEquals(FollowedLoadProgress(0, 0, 2), awaitItem())
            assertEquals(FollowedLoadProgress(1, 0, 2), awaitItem())
            // Прогресс шлётся после записи в базу: скор «a» уже там, «b» ещё ждёт ответа.
            assertEquals(listOf(1L), repository.observeScores(owner).first().map { it.score.id })

            gateB.complete(Unit)
            assertEquals(FollowedLoadProgress(2, 0, 2), awaitItem())
            awaitComplete()
        }
        assertEquals(setOf(1L, 2L), repository.observeScores(owner).first().map { it.score.id }.toSet())
    }

    @Test
    fun `a failed player is counted and the others are kept`() = runTest {
        follow("a", "b", "c")
        scoresOf("a", 1)
        network.scoresByPlayer["b"] = DataResult.Failure(DataError.Network)
        scoresOf("c", 3)

        val last = repository().refreshScores(owner).toList().last()

        assertEquals(FollowedLoadProgress(loaded = 2, failed = 1, total = 3, error = null), last)
        assertTrue(last.isDone)
        assertEquals(setOf(1L, 3L), repository().observeScores(owner).first().map { it.score.id }.toSet())
    }

    @Test
    fun `when every request fails the final progress has the error`() = runTest {
        follow("a", "b")
        network.scoresByPlayer["a"] = DataResult.Failure(DataError.Network)
        network.scoresByPlayer["b"] = DataResult.Failure(DataError.RateLimited())

        val progress = repository().refreshScores(owner).toList()

        assertEquals(2, progress.last().failed)
        assertTrue(progress.last().error != null)
        assertTrue(progress.dropLast(1).all { it.error == null })
    }

    @Test
    fun `following list error is reported and the cache is untouched`() = runTest {
        follow("a")
        scoresOf("a", 1)
        val repository = repository()
        repository.refreshScores(owner).toList()
        network.following[owner] = DataResult.Failure(DataError.Network)

        val progress = repository.refreshScores(owner).toList()

        assertEquals(listOf(FollowedLoadProgress(0, 0, 0, DataError.Network)), progress)
        assertTrue(progress.single().isDone)
        assertEquals(listOf(1L), repository.observeScores(owner).first().map { it.score.id })
    }

    @Test
    fun `no subscriptions gives empty lists and is done at once`() = runTest {
        follow()

        val progress = repository().refreshScores(owner).toList()

        assertEquals(listOf(FollowedLoadProgress(0, 0, 0)), progress)
        assertTrue(repository().observeScores(owner).first().isEmpty())
        assertTrue(network.scoresRequests.isEmpty())
    }

    @Test
    fun `unsubscribed players disappear after the next refresh`() = runTest {
        follow("a", "b")
        scoresOf("a", 1)
        scoresOf("b", 2)
        val repository = repository()
        repository.refreshScores(owner).toList()

        follow("a")
        repository.refreshScores(owner).toList()

        assertEquals(listOf(1L), repository.observeScores(owner).first().map { it.score.id })
    }

    @Test
    fun `at most six requests run at once`() = runTest {
        follow(*Array(10) { "p$it" })
        val gate = CompletableDeferred<Unit>()
        network.scoresGate = gate
        val repository = repository()

        val job = launch { repository.refreshScores(owner).collect {} }
        network.scoresInFlight.first { it == 6 }
        runCurrent()

        assertEquals(6, network.scoresInFlight.value)
        gate.complete(Unit)
        job.join()

        assertEquals(6, network.maxScoresInFlight)
        assertEquals(10, network.scoresRequests.size)
    }

    @Test
    fun `a write failure of one player counts it as failed and keeps the others`() = runTest {
        follow("a", "b", "c")
        scoresOf("a", 1)
        scoresOf("b", 2)
        scoresOf("c", 3)
        val gateB = CompletableDeferred<Unit>()
        network.playerScoresGates["b"] = gateB
        val repository = repository()

        repository.refreshScores(owner).test {
            assertEquals(FollowedLoadProgress(0, 0, 3), awaitItem())
            assertEquals(FollowedLoadProgress(1, 0, 3), awaitItem())
            assertEquals(FollowedLoadProgress(2, 0, 3), awaitItem())
            // «a» и «c» уже записаны, «b» ждёт ответа сети; ломаем таблицу ленты, чтобы его запись упала.
            assertEquals(setOf(1L, 3L), repository.observeScores(owner).first().map { it.score.id }.toSet())
            database.openHelper.writableDatabase.execSQL("DROP TABLE followed_scores")
            gateB.complete(Unit)
            assertEquals(FollowedLoadProgress(loaded = 2, failed = 1, total = 3), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `a write failure of the following list ends the flow with an error`() = runTest {
        follow("a")
        scoresOf("a", 1)
        database.openHelper.writableDatabase.execSQL("DROP TABLE followed_players")

        val progress = repository().refreshScores(owner).toList()

        val error = progress.single().error
        assertTrue("error is $error", error is DataError.Unknown)
        assertTrue(progress.single().isDone)
    }

    @Test
    fun `refreshRanking loads the owner and every followed player and orders by pp`() = runTest {
        follow("a", "b")
        profile(owner, 200.0)
        profile("a", 100.0)
        profile("b", 300.0)
        val repository = repository()

        val progress = repository.refreshRanking(owner).toList()

        assertEquals(FollowedLoadProgress(3, 0, 3), progress.last())
        assertEquals(listOf("b", owner, "a"), repository.observeRanking(owner).first().map { it.id })
    }

    @Test
    fun `refreshRanking keeps loaded players when one fails`() = runTest {
        follow("a", "b")
        profile(owner, 200.0)
        profile("a", 100.0)

        val last = repository().refreshRanking(owner).toList().last()

        assertEquals(FollowedLoadProgress(loaded = 2, failed = 1, total = 3, error = null), last)
        assertEquals(listOf(owner, "a"), repository().observeRanking(owner).first().map { it.id })
    }

    @Test
    fun `only the first hundred of one hundred fifty subscriptions are loaded`() = runTest {
        follow(*Array(150) { "p$it" })

        val scoresProgress = repository().refreshScores(owner).toList()

        assertEquals(listOf(owner), network.limitedFollowingRequests)
        assertTrue(network.followingRequests.isEmpty())
        assertEquals(100, network.scoresRequests.size)
        assertEquals((0 until 100).map { "p$it" }, network.scoresRequests.map { it.playerId })
        assertEquals(100, scoresProgress.last().total)

        val rankingProgress = repository().refreshRanking(owner).toList()

        // Сто подписок и сам владелец.
        assertEquals(101, rankingProgress.last().total)
    }

    @Test
    fun `store limit equals the network limit`() {
        assertEquals(BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT, FollowedActivityStore.MAX_FOLLOWING)
    }

    @Test
    fun `data is not fresh before the first successful refresh`() = runTest {
        val repository = repository()

        assertFalse(repository.isScoresFresh(owner))
        assertFalse(repository.isRankingFresh(owner))
    }

    @Test
    fun `a successful refresh makes data fresh for ten minutes`() = runTest {
        follow("a")
        scoresOf("a", 1)
        val repository = repository()
        repository.refreshScores(owner).toList()

        assertTrue(repository.isScoresFresh(owner))
        clock.advance(10.minutes - 1.milliseconds)
        assertTrue(repository.isScoresFresh(owner))
        clock.advance(1.milliseconds)
        assertFalse(repository.isScoresFresh(owner))
    }

    @Test
    fun `scores and ranking have their own time`() = runTest {
        follow("a")
        scoresOf("a", 1)
        val repository = repository()

        repository.refreshScores(owner).toList()

        assertTrue(repository.isScoresFresh(owner))
        assertFalse(repository.isRankingFresh(owner))
    }

    @Test
    fun `every owner has their own time`() = runTest {
        follow("a")
        val repository = repository()

        repository.refreshScores(owner).toList()

        assertTrue(repository.isScoresFresh(owner))
        assertFalse(repository.isScoresFresh("other"))
    }

    @Test
    fun `a refresh where every request failed does not update the time`() = runTest {
        follow("a", "b")
        network.scoresByPlayer["a"] = DataResult.Failure(DataError.Network)
        network.scoresByPlayer["b"] = DataResult.Failure(DataError.Network)
        val repository = repository()

        repository.refreshScores(owner).toList()

        assertFalse(repository.isScoresFresh(owner))
    }

    @Test
    fun `a failed refresh keeps the time of the earlier success`() = runTest {
        follow("a")
        scoresOf("a", 1)
        val repository = repository()
        repository.refreshScores(owner).toList()
        clock.advance(11.minutes)
        network.following[owner] = DataResult.Failure(DataError.Network)

        repository.refreshScores(owner).toList()

        assertFalse(repository.isScoresFresh(owner))
    }

    @Test
    fun `failures within a fifth of the requests still update the time`() = runTest {
        follow("a", "b", "c", "d", "e")
        network.scoresByPlayer["e"] = DataResult.Failure(DataError.Network)
        val repository = repository()

        val progress = repository.refreshScores(owner).toList()

        assertTrue(repository.isScoresFresh(owner))
        assertEquals(null, progress.last().error)
    }

    @Test
    fun `failures over a fifth of the requests do not update the time`() = runTest {
        follow("a", "b", "c", "d", "e")
        network.scoresByPlayer["d"] = DataResult.Failure(DataError.Network)
        network.scoresByPlayer["e"] = DataResult.Failure(DataError.Network)
        val repository = repository()

        val progress = repository.refreshScores(owner).toList()

        assertFalse(repository.isScoresFresh(owner))
        assertEquals(null, progress.last().error)
    }

    @Test
    fun `a refresh with many failures keeps the time of the earlier success`() = runTest {
        follow("a", "b")
        val repository = repository()
        repository.refreshScores(owner).toList()
        clock.advance(11.minutes)
        network.scoresByPlayer["b"] = DataResult.Failure(DataError.Network)

        repository.refreshScores(owner).toList()

        assertFalse(repository.isScoresFresh(owner))
    }

    @Test
    fun `no subscriptions is a successful refresh`() = runTest {
        follow()
        val repository = repository()

        repository.refreshScores(owner).toList()

        assertTrue(repository.isScoresFresh(owner))
    }

    @Test
    fun `a cancelled refresh does not update the time`() = runTest {
        follow("a")
        network.scoresGate = CompletableDeferred()
        val repository = repository()

        val job = launch { repository.refreshScores(owner).collect {} }
        runCurrent()
        job.cancel()
        runCurrent()

        assertFalse(repository.isScoresFresh(owner))
    }

    private fun testPlayer(id: String, pp: Double) = Player(
        id = id,
        name = "Name $id",
        avatarUrl = null,
        country = "UA",
        pp = pp,
        rank = 1,
        countryRank = 1,
        clans = emptyList(),
        stats = null,
    )
}
