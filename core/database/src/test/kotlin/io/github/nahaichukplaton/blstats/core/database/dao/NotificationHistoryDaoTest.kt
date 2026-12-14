package io.github.nahaichukplaton.blstats.core.database.dao

import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.entity.NotificationHistoryEntity
import io.github.nahaichukplaton.blstats.core.database.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotificationHistoryDaoTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var dao: NotificationHistoryDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        dao = database.notificationHistoryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun entry(scoreId: Long, detectedAt: Long, postedAt: Long = 0, minePp: Double? = null) =
        NotificationHistoryEntity(
            type = if (minePp == null) "NewScore" else "BeatenScore",
            scoreId = scoreId,
            playerId = "p$scoreId",
            playerName = "Player $scoreId",
            avatarUrl = null,
            leaderboardId = "lb$scoreId",
            mapName = "Song $scoreId",
            coverUrl = "https://example.com/$scoreId.jpg",
            difficulty = 9,
            mode = "Standard",
            accuracy = 0.95,
            pp = 400.0,
            mineAccuracy = minePp?.let { 0.9 },
            minePp = minePp,
            scorePostedAt = postedAt,
            detectedAt = detectedAt,
        )

    @Test
    fun `the same score is stored once`() = runTest {
        dao.insertAll(listOf(entry(1, detectedAt = 1_000)))
        dao.insertAll(listOf(entry(1, detectedAt = 2_000), entry(2, detectedAt = 2_000)))

        val stored = dao.observeAll().first()

        assertEquals(listOf(2L, 1L), stored.map { it.scoreId })
        assertEquals(1_000L, stored.single { it.scoreId == 1L }.detectedAt)
    }

    @Test
    fun `a duplicate inside one batch does not fail the batch`() = runTest {
        dao.insertAll(listOf(entry(1, detectedAt = 1_000), entry(1, detectedAt = 1_000), entry(2, detectedAt = 1_000)))

        assertEquals(2, dao.observeAll().first().size)
    }

    @Test
    fun `newest detection first, then the newest score`() = runTest {
        dao.insertAll(
            listOf(
                entry(1, detectedAt = 1_000, postedAt = 50),
                entry(2, detectedAt = 3_000, postedAt = 10),
                entry(3, detectedAt = 3_000, postedAt = 20),
                entry(4, detectedAt = 2_000, postedAt = 99),
            ),
        )

        assertEquals(listOf(3L, 2L, 4L, 1L), dao.observeAll().first().map { it.scoreId })
    }

    @Test
    fun `all fields survive a round trip`() = runTest {
        val beaten = entry(7, detectedAt = 5_000, postedAt = 4_000, minePp = 310.5)

        dao.insertAll(listOf(beaten))

        assertEquals(beaten.copy(id = 1), dao.observeAll().first().single())
    }

    @Test
    fun `latest detection time follows the inserts and is null when empty`() = runTest {
        assertNull(dao.observeLatestDetectedAt().first())

        dao.insertAll(listOf(entry(1, detectedAt = 1_000), entry(2, detectedAt = 4_000)))

        assertEquals(4_000L, dao.observeLatestDetectedAt().first())
    }

    @Test
    fun `clear removes everything and the score can be recorded again`() = runTest {
        dao.insertAll(listOf(entry(1, detectedAt = 1_000)))

        dao.clear()

        assertEquals(emptyList<NotificationHistoryEntity>(), dao.observeAll().first())
        assertNull(dao.observeLatestDetectedAt().first())
        dao.insertAll(listOf(entry(1, detectedAt = 9_000)))
        assertEquals(1, dao.observeAll().first().size)
    }
}
