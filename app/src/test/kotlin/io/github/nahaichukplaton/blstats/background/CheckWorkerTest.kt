package io.github.nahaichukplaton.blstats.background

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationDetector
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeFollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.widget.InMemoryPreferences
import io.github.nahaichukplaton.blstats.widget.MutableTestClock
import io.github.nahaichukplaton.blstats.widget.testCompareConfigStore
import io.github.nahaichukplaton.blstats.widget.testConfigStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class CheckWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val followed = FakeFollowedActivityRepository()
    private val widget = FakeWidgetController(present = true)
    private val settings = FakeNotificationSettingsRepository(NotificationSettings(enabled = true))
    private var checkLog: BackgroundCheckLog = DataStoreBackgroundCheckLog(InMemoryPreferences())

    private val factory = object : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ): ListenableWorker = CheckWorker(
            appContext,
            workerParameters,
            BackgroundCheck(
                myProfile = FakeMyProfileRepository(SampleData.alice.id),
                players = FakePlayerRepository(),
                followed = followed,
                scores = FakeScoreRepository(),
                notificationSettings = settings,
                baselines = settings,
                detector = NotificationDetector(),
                notifier = FakeAlertNotifier(),
                history = FakeNotificationHistory(),
                widget = widget,
                widgetConfigs = testConfigStore(),
                compareWidgets = CompareWidgetBackground(
                    pinned = FakePinnedComparisonRepository(),
                    configs = testCompareConfigStore(),
                    players = FakePlayerRepository(),
                    scores = FakeScoreRepository(),
                    refreshTimes = testConfigStore(),
                    clock = MutableTestClock(),
                ),
                profileReminder = testProfileReminder(),
                checkLog = checkLog,
                log = RecordingBackgroundLog(),
                clock = MutableTestClock(),
                dispatcher = Dispatchers.Unconfined,
            ),
        )
    }

    private fun worker(attempt: Int = 0) = TestListenableWorkerBuilder<CheckWorker>(context)
        .setWorkerFactory(factory)
        .setRunAttemptCount(attempt)
        .build()

    @Test
    fun `a normal run succeeds and redraws the widget`() = runBlocking {
        assertEquals(ListenableWorker.Result.success(), worker().doWork())

        assertEquals(1, widget.updates)
        assertEquals(listOf(SampleData.alice.id), followed.scoresRefreshRequests)
    }

    @Test
    fun `a network failure is retried`() = runBlocking {
        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0, error = DataError.Network)) }

        assertEquals(ListenableWorker.Result.retry(), worker().doWork())
    }

    @Test
    fun `after the last attempt a failure waits for the next hourly run`() = runBlocking {
        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0, error = DataError.Network)) }

        assertEquals(
            ListenableWorker.Result.success(),
            worker(attempt = CheckWorker.MAX_ATTEMPTS).doWork(),
        )
    }

    @Test
    fun `a failing status write neither fails the worker nor hides a retry`() = runBlocking {
        checkLog = object : BackgroundCheckLog {
            override suspend fun markChecked(at: Instant) = throw IOException("disk full")
        }
        assertEquals(ListenableWorker.Result.success(), worker().doWork())

        followed.scoresRefresh = { flowOf(FollowedLoadProgress(0, 0, 0, error = DataError.Network)) }
        assertEquals(ListenableWorker.Result.retry(), worker().doWork())
    }
}
