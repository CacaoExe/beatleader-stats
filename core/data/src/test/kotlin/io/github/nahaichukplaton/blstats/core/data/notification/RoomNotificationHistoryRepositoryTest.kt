package io.github.nahaichukplaton.blstats.core.data.notification

import android.database.sqlite.SQLiteException
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.data.repository.InMemoryPreferences
import io.github.nahaichukplaton.blstats.core.data.repository.RecordingDataLog
import io.github.nahaichukplaton.blstats.core.data.repository.WriteFailingPreferences
import io.github.nahaichukplaton.blstats.core.data.repository.failWritesTo
import io.github.nahaichukplaton.blstats.core.data.repository.inMemoryDatabase
import io.github.nahaichukplaton.blstats.core.data.repository.testScore
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RoomNotificationHistoryRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private val preferences = InMemoryPreferences()
    private val log = RecordingDataLog()

    @Before
    fun setUp() {
        database = inMemoryDatabase()
    }

    @After
    fun tearDown() = database.close()

    private fun TestScope.repository() = RoomNotificationHistoryRepository(
        dao = database.notificationHistoryDao(),
        dataStore = preferences,
        log = log,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun followed(id: Long) = FollowedScore(
        score = testScore(id, playerId = "bob"),
        player = FollowedPlayer("bob", "Bob", avatarUrl = "https://example.com/bob.png", mutual = false),
    )

    private val t1 = Instant.parse("2026-12-10T10:00:00Z")
    private val t2 = Instant.parse("2026-12-10T11:00:00Z")

    @Test
    fun `a recorded alert comes back with typed fields`() = runTest {
        val repository = repository()
        val mine = testScore(900, playerId = "alice", pp = 280.0)

        repository.record(listOf(NotificationAlert(NotificationType.BeatenScore, followed(1), mine)), t1)

        val record = repository.observe().first().single()
        val score = followed(1).score
        assertEquals(NotificationType.BeatenScore, record.type)
        assertEquals(1L, record.scoreId)
        assertEquals("Bob", record.playerName)
        assertEquals("https://example.com/bob.png", record.avatarUrl)
        assertEquals(score.map.name, record.mapName)
        assertEquals(score.leaderboardId, record.leaderboardId)
        assertEquals(9, record.difficulty)
        assertEquals(score.pp, record.pp, 0.0)
        assertEquals(280.0, record.minePp!!, 0.0)
        assertEquals(mine.accuracy, record.mineAccuracy!!, 0.0)
        assertEquals(score.postedAt, record.scorePostedAt)
        assertEquals(t1, record.detectedAt)
    }

    @Test
    fun `an alert without my score has no mine fields`() = runTest {
        val repository = repository()

        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)

        val record = repository.observe().first().single()
        assertNull(record.minePp)
        assertNull(record.mineAccuracy)
    }

    @Test
    fun `the same score is not recorded twice`() = runTest {
        val repository = repository()
        val alert = NotificationAlert(NotificationType.NewScore, followed(1))

        repository.record(listOf(alert), t1)
        repository.record(listOf(alert, NotificationAlert(NotificationType.NewScore, followed(2))), t2)

        val records = repository.observe().first()
        assertEquals(setOf(1L, 2L), records.map { it.scoreId }.toSet())
        assertEquals(t1, records.single { it.scoreId == 1L }.detectedAt)
    }

    @Test
    fun `clearAll empties the history`() = runTest {
        val repository = repository()
        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)

        repository.clearAll()

        assertTrue(repository.observe().first().isEmpty())
    }

    @Test
    fun `nothing is unread while the history is empty`() = runTest {
        assertFalse(repository().hasUnread.first())
    }

    @Test
    fun `a new record is unread until marked seen`() = runTest {
        val repository = repository()

        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)
        assertTrue(repository.hasUnread.first())

        repository.markSeen(t2)
        assertFalse(repository.hasUnread.first())
    }

    @Test
    fun `a record found after the last seen mark is unread again`() = runTest {
        val repository = repository()
        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)
        repository.markSeen(t1)
        assertFalse(repository.hasUnread.first())

        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(2))), t2)

        assertTrue(repository.hasUnread.first())
    }

    @Test
    fun `clearing the history clears the unread flag`() = runTest {
        val repository = repository()
        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)

        repository.clearAll()

        assertFalse(repository.hasUnread.first())
    }

    @Test
    fun `the last seen time is null until the history was marked seen`() = runTest {
        val repository = repository()
        assertNull(repository.lastSeenAt())

        repository.markSeen(t2)

        assertEquals(t2, repository.lastSeenAt())
    }

    @Test
    fun `a storage failure while clearing the history is logged and does not throw`() = runTest {
        val repository = repository()
        repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)
        database.failWritesTo("notification_history")

        repository.clearAll()

        assertEquals(1, log.warnings.size)
        assertEquals(1, repository.observe().first().size)
    }

    @Test
    fun `a storage failure while recording still throws for the background check to log`() = runTest {
        val repository = repository()
        database.failWritesTo("notification_history")

        val thrown = runCatching {
            repository.record(listOf(NotificationAlert(NotificationType.NewScore, followed(1))), t1)
        }.exceptionOrNull()

        assertTrue(thrown is SQLiteException)
    }

    @Test
    fun `a failed write of the seen time is logged and does not throw`() = runTest {
        val failing = RoomNotificationHistoryRepository(
            dao = database.notificationHistoryDao(),
            dataStore = WriteFailingPreferences(IOException("disk is full")),
            log = log,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        failing.markSeen(t1)

        assertEquals(1, log.warnings.size)
    }
}
