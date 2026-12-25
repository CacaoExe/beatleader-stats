package io.github.nahaichukplaton.blstats.background

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.widget.InMemoryPreferences
import io.github.nahaichukplaton.blstats.widget.MutableTestClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileReminderTest {
    private val start = Instant.parse("2026-12-01T12:00:00Z")
    private val clock = MutableTestClock(start)
    private val myProfile = FakeMyProfileRepository(null)
    private val notifier = FakeAlertNotifier()
    private val storage = FlakyPreferences()
    private val log = RecordingBackgroundLog()

    private fun reminder(zone: String = "UTC") =
        testProfileReminder(myProfile, notifier, clock, storage, log, ZoneId.of(zone))

    private suspend fun ProfileReminder.checkAt(time: Instant) {
        clock.now = time
        check(notificationsActive = true)
    }

    @Test
    fun `the first reminder comes a day after the missing profile was first seen`() = runTest {
        val reminder = reminder()
        reminder.checkAt(start)
        reminder.checkAt(start.plus(Duration.ofDays(1)).minusSeconds(60))
        assertEquals(0, notifier.remindersShown)

        reminder.checkAt(start.plus(Duration.ofDays(1)))

        assertEquals(1, notifier.remindersShown)
    }

    @Test
    fun `it comes once a day and three times at most, also after a restart`() = runTest {
        for (hour in 0L..10 * 24) reminder().checkAt(start.plus(Duration.ofHours(hour)))

        assertEquals(3, notifier.remindersShown)
    }

    @Test
    fun `hourly checks of one day show one reminder`() = runTest {
        val reminder = reminder()
        for (hour in 0L..47) reminder.checkAt(start.plus(Duration.ofHours(hour)))

        assertEquals(1, notifier.remindersShown)
    }

    @Test
    fun `it comes only from 10 to 20 of the local time`() = runTest {
        // Токио: UTC+9, поэтому 10:00 там — 01:00 UTC, а 20:00 — 11:00 UTC.
        val expected = mapOf(
            "2026-12-05T00:59:00Z" to 0,
            "2026-12-05T01:00:00Z" to 1,
            "2026-12-05T10:59:00Z" to 1,
            "2026-12-05T11:00:00Z" to 0,
        )

        expected.forEach { (time, shown) ->
            val notifier = FakeAlertNotifier()
            val reminder = testProfileReminder(myProfile, notifier, clock, zone = ZoneId.of("Asia/Tokyo"))
            reminder.checkAt(start)
            reminder.checkAt(Instant.parse(time))
            assertEquals(shown, notifier.remindersShown, time)
        }
    }

    @Test
    fun `a pinned profile resets the count and takes the reminder away`() = runTest {
        val reminder = reminder()
        for (day in 0L..5) reminder.checkAt(start.plus(Duration.ofDays(day)))
        assertEquals(3, notifier.remindersShown)
        assertTrue(notifier.reminderVisible)

        myProfile.setMyPlayerId("1")
        reminder.checkAt(start.plus(Duration.ofDays(6)))
        assertFalse(notifier.reminderVisible)

        myProfile.setMyPlayerId(null)
        reminder.checkAt(start.plus(Duration.ofDays(7)))
        assertEquals(3, notifier.remindersShown)
        reminder.checkAt(start.plus(Duration.ofDays(8)))
        assertEquals(4, notifier.remindersShown)
    }

    @Test
    fun `a reminder forbidden by the system is not counted`() = runTest {
        val reminder = reminder()
        notifier.reminderAllowed = false
        for (day in 0L..5) reminder.checkAt(start.plus(Duration.ofDays(day)))
        assertEquals(0, notifier.remindersShown)

        notifier.reminderAllowed = true
        for (day in 6L..12) reminder.checkAt(start.plus(Duration.ofDays(day)))

        assertEquals(3, notifier.remindersShown)
    }

    @Test
    fun `when the mark cannot be stored nothing is shown and nothing is thrown`() = runTest {
        val reminder = reminder()
        reminder.checkAt(start)
        storage.failWrites = true

        reminder.checkAt(start.plus(Duration.ofDays(1)))

        assertEquals(0, notifier.remindersShown)
        assertEquals(1, log.warnings.size)

        storage.failWrites = false
        reminder.checkAt(start.plus(Duration.ofDays(1)).plusSeconds(3600))
        assertEquals(1, notifier.remindersShown)
    }

    @Test
    fun `a failed reset still takes the reminder away`() = runTest {
        val reminder = reminder()
        reminder.checkAt(start)
        reminder.checkAt(start.plus(Duration.ofDays(1)))
        storage.failWrites = true

        reminder.reset()

        assertFalse(notifier.reminderVisible)
        assertEquals(1, log.warnings.size)
    }

    @Test
    fun `switching notifications off starts the day again but keeps the count`() = runTest {
        val reminder = reminder()
        reminder.checkAt(start)
        reminder.checkAt(start.plus(Duration.ofDays(1)))
        assertEquals(1, notifier.remindersShown)

        reminder.check(notificationsActive = false)
        assertFalse(notifier.reminderVisible)

        val enabledAgain = start.plus(Duration.ofDays(5))
        reminder.checkAt(enabledAgain)
        assertEquals(1, notifier.remindersShown)
        reminder.checkAt(enabledAgain.plus(Duration.ofDays(1)))
        assertEquals(2, notifier.remindersShown)

        for (day in 2L..6) reminder.checkAt(enabledAgain.plus(Duration.ofDays(day)))
        assertEquals(3, notifier.remindersShown)
    }

    @Test
    fun `a clock moved back starts the day again but keeps the count`() = runTest {
        val reminder = reminder()
        reminder.checkAt(start)
        reminder.checkAt(start.plus(Duration.ofDays(1)))

        val movedBack = start.minus(Duration.ofDays(30))
        reminder.checkAt(movedBack)
        assertEquals(1, notifier.remindersShown)
        for (day in 1L..6) reminder.checkAt(movedBack.plus(Duration.ofDays(day)))

        assertEquals(3, notifier.remindersShown)
    }

    /** Закрепление ждёт конца проверки: иначе она показала бы напоминание уже после того, как его убрали. */
    @Test
    fun `a profile pinned while the check stores its mark leaves no reminder`() = runTest {
        val reminder = reminder()
        reminder.checkAt(start)
        val gate = CompletableDeferred<Unit>()
        storage.gate = gate
        clock.now = start.plus(Duration.ofDays(1))
        launch { reminder.check(notificationsActive = true) }
        runCurrent()

        myProfile.setMyPlayerId("1")
        launch { reminder.reset() }
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, notifier.remindersShown)
        assertFalse(notifier.reminderVisible)
    }

    @Test
    fun `nothing is stored while notifications are off`() = runTest {
        val reminder = reminder()
        clock.now = start
        reminder.check(notificationsActive = false)

        reminder.checkAt(start.plus(Duration.ofDays(1)))

        assertEquals(0, notifier.remindersShown)
    }
}

/** Хранилище в памяти, запись в которое по команде падает, как при нехватке места. */
private class FlakyPreferences(
    private val delegate: DataStore<Preferences> = InMemoryPreferences(),
) : DataStore<Preferences> by delegate {
    var failWrites = false

    /** Пока не завершён, запись ждёт. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        gate?.await()
        if (failWrites) throw IOException("no space left on device")
        return delegate.updateData(transform)
    }
}
