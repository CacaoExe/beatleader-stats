package io.github.nahaichukplaton.blstats.core.data.repository

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class PlayerAwardsRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var network: FakePlayerAwardsDataSource
    private lateinit var repository: PlayerAwardsRepository
    private val log = RecordingDataLog()

    private val badge = Badge(1, "Champion", "https://example.com/b.png", null, Instant.ofEpochSecond(1_700_000_000))
    private val achievement = Achievement(
        id = 5,
        name = "Ranked Week 100",
        description = "Poll",
        iconUrl = "https://example.com/a.png",
        level = 1,
        maxLevel = 2,
        levelName = "Poll Participant",
        awardedAt = Instant.ofEpochSecond(1_720_000_000),
    )

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        network = FakePlayerAwardsDataSource()
        repository = OfflineFirstPlayerAwardsRepository(network, database.playerAwardsDao(), log)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `awards are empty until refreshed and then come from the database`() = runTest {
        network.badges = DataResult.Success(listOf(badge))
        network.achievements = DataResult.Success(listOf(achievement))

        repository.observeAwards("p1").test {
            assertEquals(PlayerAwards(), awaitItem())

            assertEquals(DataResult.Success(Unit), repository.refreshAwards("p1"))

            // Room сообщает о таблицах по отдельности, поэтому до итогового состояния может прийти промежуточное.
            val expected = PlayerAwards(listOf(badge), listOf(achievement))
            var latest = awaitItem()
            while (latest != expected) latest = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf("p1"), network.badgeRequests)
        assertEquals(listOf("p1"), network.achievementRequests)
    }

    @Test
    fun `cached awards survive a failed refresh`() = runTest {
        network.badges = DataResult.Success(listOf(badge))
        network.achievements = DataResult.Success(listOf(achievement))
        repository.refreshAwards("p1")

        network.badges = DataResult.Failure(DataError.Network)
        val result = repository.refreshAwards("p1")

        assertEquals(DataResult.Failure(DataError.Network), result)
        assertEquals(PlayerAwards(listOf(badge), listOf(achievement)), repository.observeAwards("p1").first())
    }

    @Test
    fun `a failing achievements request keeps the old badges too`() = runTest {
        network.badges = DataResult.Success(listOf(badge))
        repository.refreshAwards("p1")

        network.badges = DataResult.Success(emptyList())
        network.achievements = DataResult.Failure(DataError.RateLimited())
        repository.refreshAwards("p1")

        assertEquals(listOf(badge), repository.observeAwards("p1").first().badges)
    }

    @Test
    fun `a refresh replaces what was stored`() = runTest {
        network.badges = DataResult.Success(listOf(badge))
        network.achievements = DataResult.Success(listOf(achievement))
        repository.refreshAwards("p1")

        network.badges = DataResult.Success(emptyList())
        network.achievements = DataResult.Success(emptyList())
        repository.refreshAwards("p1")

        assertEquals(PlayerAwards(), repository.observeAwards("p1").first())
    }

    @Test
    fun `duplicate ids from the API are stored once and keep the first`() = runTest {
        network.badges = DataResult.Success(listOf(badge, badge.copy(description = "Duplicate")))
        network.achievements = DataResult.Success(listOf(achievement, achievement.copy(name = "Duplicate")))

        assertEquals(DataResult.Success(Unit), repository.refreshAwards("p1"))

        assertEquals(PlayerAwards(listOf(badge), listOf(achievement)), repository.observeAwards("p1").first())
    }

    @Test
    fun `an unknown player is NotFound and nothing is stored`() = runTest {
        network.badges = DataResult.Failure(DataError.NotFound)

        assertEquals(DataResult.Failure(DataError.NotFound), repository.refreshAwards("nobody"))
        assertEquals(PlayerAwards(), repository.observeAwards("nobody").first())
    }

    @Test
    fun `a storage failure while storing the awards is a Failure`() = runTest {
        network.badges = DataResult.Success(listOf(badge))
        network.achievements = DataResult.Success(listOf(achievement))
        database.failWritesTo("player_badges")

        val result = repository.refreshAwards("p1")

        assertTrue("result is $result", (result as DataResult.Failure).error is DataError.Unknown)
        assertEquals(1, log.warnings.size)
    }
}
