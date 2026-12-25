package io.github.nahaichukplaton.blstats.background

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import io.github.nahaichukplaton.blstats.widget.MutableTestClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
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
import java.io.IOException
import java.time.Duration
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WorkSchedulerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeNotificationSettingsRepository()
    private val widget = FakeWidgetController()
    private val myProfile = FakeMyProfileRepository(null)
    private val pins = FakePinnedComparisonRepository()
    private val theme = FakeThemeRepository()
    private val notifier = FakeAlertNotifier()
    private val clock = MutableTestClock()
    private val reminder = testProfileReminder(myProfile, notifier, clock)
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: WorkScheduler
    private val uncaught = mutableListOf<Throwable>()
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun setUp() {
        // Сбой, дошедший до обработчика потока, на устройстве уронил бы процесс.
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        workManager = WorkManager.getInstance(context)
        scheduler = schedulerOf(Dispatchers.Unconfined, myProfile)
    }

    @After
    fun restoreHandler() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    }

    private fun schedulerOf(dispatcher: CoroutineDispatcher, profile: MyProfileRepository) = WorkScheduler(
        workManager,
        widget,
        settings,
        profile,
        pins,
        theme,
        notifier,
        reminder,
        dispatcher,
    )

    private fun periodic(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(WorkScheduler.PERIODIC_NAME).get()
            .filter { it.state != WorkInfo.State.CANCELLED }

    @Test
    fun `nothing is scheduled without a widget or notifications`() = runBlocking {
        scheduler.sync()

        assertTrue(periodic().isEmpty())
    }

    @Test
    fun `a widget alone schedules an hourly check that needs a network`() = runBlocking {
        widget.present = true

        scheduler.sync()

        val info = periodic().single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(NetworkType.CONNECTED, info.constraints.requiredNetworkType)
        assertEquals(TimeUnit.HOURS.toMillis(1), info.periodicityInfo?.repeatIntervalMillis)
    }

    @Test
    fun `notifications alone schedule the check`() = runBlocking {
        settings.setEnabled(true)

        scheduler.sync()

        assertEquals(1, periodic().size)
    }

    @Test
    fun `scheduling twice keeps the same work`() = runBlocking {
        settings.setEnabled(true)
        scheduler.sync()
        val first = periodic().single().id

        scheduler.sync()

        assertEquals(first, periodic().single().id)
    }

    @Test
    fun `the check is cancelled when neither is needed any more`() = runBlocking {
        settings.setEnabled(true)
        scheduler.sync()

        settings.setEnabled(false)
        scheduler.sync()

        assertTrue(periodic().isEmpty())
    }

    @Test
    fun `enabled notifications without any active type do not need the check`() = runBlocking {
        settings.setEnabled(true)
        NotificationType.entries.forEach {
            settings.setTypeEnabled(it, false)
        }

        scheduler.sync()

        assertTrue(periodic().isEmpty())
    }

    @Test
    fun `syncing follows the notification switch`() = runBlocking {
        scheduler.startSyncing()
        assertTrue(periodic().isEmpty())

        settings.setEnabled(true)
        assertEquals(1, periodic().size)

        settings.setEnabled(false)
        assertTrue(periodic().isEmpty())
    }

    @Test
    fun `a compare widget alone schedules the hourly check too`() = runBlocking {
        widget.compareIds = listOf(4)

        scheduler.sync()

        assertEquals(1, periodic().size)
    }

    @Test
    fun `pinning another comparison redraws the widgets and loads the pair when a compare widget is placed`() =
        runBlocking {
            widget.compareIds = listOf(4)
            pins.pin("1", "2")
            scheduler.startSyncing()
            assertEquals(0, widget.updates)

            pins.pin("1", "3")

            assertEquals(1, widget.updates)
            assertEquals(1, checkNowWork().size)
        }

    @Test
    fun `unpinning redraws the compare widget but loads nothing`() = runBlocking {
        widget.compareIds = listOf(4)
        pins.pin("1", "2")
        scheduler.startSyncing()

        pins.unpin()

        assertEquals(1, widget.updates)
        assertTrue(checkNowWork().isEmpty())
    }

    @Test
    fun `a new pin without a compare widget does not trigger a check`() = runBlocking {
        widget.present = true
        scheduler.startSyncing()

        pins.pin("1", "2")

        assertTrue(checkNowWork().isEmpty())
    }

    private fun checkNowWork(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(WorkScheduler.NOW_NAME).get()
            .filter { it.state != WorkInfo.State.CANCELLED }

    @Test
    fun `the channels are created when notifications get enabled, not before`() = runBlocking {
        scheduler.startSyncing()
        assertEquals(0, notifier.channelRequests)

        settings.setEnabled(true)

        assertEquals(1, notifier.channelRequests)
    }

    @Test
    fun `the first values of the profile and the theme do not redraw the widget`() = runBlocking {
        widget.present = true
        myProfile.setMyPlayerId("1")

        scheduler.startSyncing()

        assertEquals(0, widget.updates)
        assertTrue(checkNowWork().isEmpty())
    }

    @Test
    fun `changing my profile redraws the widget and loads the new profile`() = runBlocking {
        widget.present = true
        scheduler.startSyncing()

        myProfile.setMyPlayerId("2")

        assertEquals(1, widget.updates)
        assertEquals(1, checkNowWork().size)
    }

    @Test
    fun `unpinning redraws the widget but loads nothing`() = runBlocking {
        widget.present = true
        myProfile.setMyPlayerId("1")
        scheduler.startSyncing()

        myProfile.setMyPlayerId(null)

        assertEquals(1, widget.updates)
        assertTrue(checkNowWork().isEmpty())
    }

    @Test
    fun `pinning a profile takes the reminder away at once and starts its count again`() = runBlocking {
        scheduler.startSyncing()
        reminder.check(notificationsActive = true)
        clock.now = clock.now.plus(Duration.ofDays(1))
        reminder.check(notificationsActive = true)
        assertTrue(notifier.reminderVisible)

        myProfile.setMyPlayerId("1")

        assertFalse(notifier.reminderVisible)

        // Открепили до следующей проверки: первое напоминание снова не раньше чем через сутки.
        myProfile.setMyPlayerId(null)
        clock.now = clock.now.plus(Duration.ofDays(1))
        reminder.check(notificationsActive = true)
        assertEquals(1, notifier.remindersShown)
    }

    /** Без виджета периодическая работа снимается, и проверка уже не придёт. */
    @Test
    fun `switching notifications off takes the reminder away and starts its day again`() = runBlocking {
        settings.setEnabled(true)
        scheduler.startSyncing()
        reminder.check(notificationsActive = true)
        clock.now = clock.now.plus(Duration.ofDays(1))
        reminder.check(notificationsActive = true)
        assertTrue(notifier.reminderVisible)

        settings.setEnabled(false)

        assertFalse(notifier.reminderVisible)

        clock.now = clock.now.plus(Duration.ofDays(5))
        settings.setEnabled(true)
        reminder.check(notificationsActive = true)
        assertEquals(1, notifier.remindersShown)
    }

    @Test
    fun `without a widget a new profile does not trigger a check`() = runBlocking {
        scheduler.startSyncing()

        myProfile.setMyPlayerId("2")

        assertTrue(checkNowWork().isEmpty())
    }

    @Test
    fun `changing the theme redraws the widget without a check`() = runBlocking {
        widget.present = true
        myProfile.setMyPlayerId("1")
        scheduler.startSyncing()

        theme.setTheme(ThemeChoice.Dusk)

        assertEquals(1, widget.updates)
        assertTrue(checkNowWork().isEmpty())
    }

    @Test
    fun `changing the button shape alone does not redraw the widget`() = runBlocking {
        widget.present = true
        scheduler.startSyncing()

        theme.setButtonShape(ButtonShapeChoice.Pill)

        assertEquals(0, widget.updates)
    }

    @Test
    fun `a failing redraw does not escape, the check is still requested and the next change is handled`() =
        runBlocking {
            widget.present = true
            scheduler.startSyncing()
            widget.updateFailure = IOException("no space left on device")

            myProfile.setMyPlayerId("2")

            assertTrue("escaped: $uncaught", uncaught.isEmpty())
            assertEquals(1, checkNowWork().size)

            widget.updateFailure = null
            theme.setTheme(ThemeChoice.Dusk)

            assertEquals(1, widget.updates)
            assertTrue("escaped: $uncaught", uncaught.isEmpty())
        }

    @Test
    fun `a failing widget lookup does not escape and the next profile change is handled`() = runBlocking {
        widget.present = true
        scheduler.startSyncing()
        widget.existsFailure = IOException("read failed")

        myProfile.setMyPlayerId("2")

        assertTrue("escaped: $uncaught", uncaught.isEmpty())
        assertEquals(1, widget.updates)

        widget.existsFailure = null
        myProfile.setMyPlayerId("3")

        assertEquals(2, widget.updates)
        assertEquals(1, checkNowWork().size)
    }

    @Test
    fun `a failing compare widget redraw does not escape`() = runBlocking {
        widget.compareIds = listOf(4)
        scheduler.startSyncing()
        widget.updateFailure = IOException("no space left on device")

        pins.pin("1", "2")

        assertTrue("escaped: $uncaught", uncaught.isEmpty())
        assertEquals(1, checkNowWork().size)
    }

    @Test
    fun `a failing first sync does not escape and the schedule still follows the switch`() = runBlocking {
        widget.existsFailure = IOException("read failed")

        scheduler.startSyncing()

        assertTrue("escaped: $uncaught", uncaught.isEmpty())

        widget.existsFailure = null
        settings.setEnabled(true)

        assertEquals(1, periodic().size)
    }

    @Test
    fun `a failing theme redraw does not escape and the next theme is handled`() = runBlocking {
        scheduler.startSyncing()
        widget.updateFailure = IOException("no space left on device")

        theme.setTheme(ThemeChoice.Dusk)

        assertTrue("escaped: $uncaught", uncaught.isEmpty())

        widget.updateFailure = null
        theme.setTheme(ThemeChoice.Saber)

        assertEquals(1, widget.updates)
    }

    @Test
    fun `a failing read of a flow is retried and the first value after it is still the baseline`() = runTest {
        val id = MutableStateFlow<String?>("1")
        val reads = ReadsOf(id, failFirst = 1)
        val scheduler = schedulerOf(StandardTestDispatcher(testScheduler), reads)

        scheduler.startSyncing()
        advanceUntilIdle()

        assertEquals(2, reads.subscriptions)
        assertEquals(0, widget.updates)

        id.value = "2"
        advanceUntilIdle()

        assertEquals(1, widget.updates)
        assertTrue("escaped: $uncaught", uncaught.isEmpty())
    }

    @Test
    fun `a flow that failed ten times in a row recovers and the next change is handled`() = runTest {
        val id = MutableStateFlow<String?>("1")
        val reads = ReadsOf(id, failFirst = 10)
        val scheduler = schedulerOf(StandardTestDispatcher(testScheduler), reads)

        scheduler.startSyncing()
        // Паузы растут (1,5 с, 3, 6, ...) и упираются в минуту: десять сбоев занимают около 335 с.
        advanceTimeBy(400_000L)
        runCurrent()

        assertEquals(11, reads.subscriptions)
        assertEquals(0, widget.updates)

        id.value = "2"
        runCurrent()

        assertEquals(1, widget.updates)
        assertTrue("escaped: $uncaught", uncaught.isEmpty())
    }

    /** Мой профиль, чьё чтение падает [failFirst] раз подряд, как `dataStore.data` при `IOException`. */
    private class ReadsOf(private val id: Flow<String?>, private val failFirst: Int) : MyProfileRepository {
        var subscriptions = 0
            private set

        override val myPlayerId: Flow<String?> = flow {
            subscriptions++
            if (subscriptions <= failFirst) throw IOException("read failed")
            emitAll(id)
        }

        override suspend fun setMyPlayerId(playerId: String?) = Unit
    }
}
