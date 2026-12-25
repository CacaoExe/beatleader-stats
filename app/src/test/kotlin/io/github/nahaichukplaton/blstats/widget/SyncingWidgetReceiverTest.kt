package io.github.nahaichukplaton.blstats.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.nahaichukplaton.blstats.background.FakeAlertNotifier
import io.github.nahaichukplaton.blstats.background.FakeWidgetController
import io.github.nahaichukplaton.blstats.background.WorkScheduler
import io.github.nahaichukplaton.blstats.background.testProfileReminder
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowBroadcastPendingResult
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
class SyncingWidgetReceiverTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val widget = FakeWidgetController()
    private val settings = FakeNotificationSettingsRepository()
    private val configs = testConfigStore()
    private val compareConfigs = testCompareConfigStore()
    private lateinit var workManager: WorkManager
    private lateinit var entry: WidgetSchedulerEntryPoint

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        workManager = WorkManager.getInstance(context)
        val scheduler = WorkScheduler(
            workManager,
            widget,
            settings,
            FakeMyProfileRepository(null),
            FakePinnedComparisonRepository(),
            FakeThemeRepository(),
            FakeAlertNotifier(),
            testProfileReminder(),
            Dispatchers.Unconfined,
        )
        entry = object : WidgetSchedulerEntryPoint {
            override fun scheduler() = scheduler

            override fun configs() = configs

            override fun compareConfigs() = compareConfigs

            override fun dispatcher(): CoroutineDispatcher = Dispatchers.Unconfined
        }
    }

    private val profileReceiver = object : BlStatsWidgetReceiver() {
        override fun entryPoint(context: Context) = entry
    }

    private val compareReceiver = object : CompareWidgetReceiver() {
        override fun entryPoint(context: Context) = entry
    }

    /**
     * Glance в `onDeleted` берёт рассылку через `goAsync()` и в конце вызывает `finish()`; вне системной рассылки там
     * `null`, и NPE из его корутины доехал бы до соседнего `runTest`. Подкладываем рассылку, как её даёт система.
     */
    private fun BroadcastReceiver.withBroadcast(): BroadcastReceiver = apply {
        // `create` у тени пакетный, поэтому через рефлексию.
        val pending = ReflectionHelpers.callStaticMethod<BroadcastReceiver.PendingResult>(
            ShadowBroadcastPendingResult::class.java,
            "create",
            ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, 0),
            ReflectionHelpers.ClassParameter.from(String::class.java, null),
            ReflectionHelpers.ClassParameter.from(Bundle::class.java, null),
            ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, false),
        )
        ReflectionHelpers.callInstanceMethod<Any>(
            this,
            "setPendingResult",
            ReflectionHelpers.ClassParameter.from(BroadcastReceiver.PendingResult::class.java, pending),
        )
    }

    private fun work(name: String): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(name).get().filter { it.state != WorkInfo.State.CANCELLED }

    /** Работа приёмника идёт вне его вызова и без сигнала о конце: ждём, пока появится нужное следствие. */
    private fun awaitUntil(what: String, condition: suspend () -> Boolean) = runBlocking {
        try {
            withTimeout(AWAIT_MILLIS) { while (!condition()) delay(POLL_MILLIS) }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssertionError("Timed out waiting for: $what", e)
        }
    }

    @Test
    fun `the first widget schedules the hourly check and asks for one check right away`() {
        widget.present = true

        profileReceiver.withBroadcast()

        profileReceiver.onEnabled(context)

        awaitUntil("the periodic check") { work(WorkScheduler.PERIODIC_NAME).size == 1 }
        awaitUntil("the check right away") { work(WorkScheduler.NOW_NAME).size == 1 }
    }

    @Test
    fun `the compare widget receiver schedules the check too`() {
        widget.compareIds = listOf(4)

        compareReceiver.withBroadcast()

        compareReceiver.onEnabled(context)

        awaitUntil("the periodic check") { work(WorkScheduler.PERIODIC_NAME).size == 1 }
        awaitUntil("the check right away") { work(WorkScheduler.NOW_NAME).size == 1 }
    }

    @Test
    fun `removing the last widget cancels the schedule when notifications are off`() {
        widget.present = true
        runBlocking { entry.scheduler().sync() }
        assertEquals(1, work(WorkScheduler.PERIODIC_NAME).size)
        widget.present = false

        profileReceiver.withBroadcast()

        profileReceiver.onDisabled(context)

        awaitUntil("the schedule to be cancelled") { work(WorkScheduler.PERIODIC_NAME).isEmpty() }
        assertTrue(work(WorkScheduler.NOW_NAME).isEmpty())
    }

    @Test
    fun `removing the last widget keeps the schedule while notifications are on`() {
        runBlocking {
            settings.setEnabled(true)
            widget.present = true
            entry.scheduler().sync()
        }
        widget.present = false

        profileReceiver.withBroadcast()

        profileReceiver.onDisabled(context)

        // Ждать нечего (ничего не должно появиться). Unconfined и WorkManager из тестовой библиотеки отрабатывают
        // внутри вызова, на этом же держатся тесты WorkSchedulerTest; ошибочная отмена видна сразу.
        assertEquals(1, work(WorkScheduler.PERIODIC_NAME).size)
    }

    @Test
    fun `deleted profile widgets lose their settings and the others keep theirs`() {
        runBlocking {
            configs.save(1, WidgetConfig(playerId = "1"))
            configs.save(2, WidgetConfig(playerId = "2"))
            configs.save(3, WidgetConfig(playerId = "3"))
        }

        profileReceiver.withBroadcast()

        profileReceiver.onDeleted(context, intArrayOf(1, 2))

        awaitUntil("the settings of the deleted widgets to be gone") {
            configs.get(1) == null && configs.get(2) == null
        }
        assertNotNull(runBlocking { configs.get(3) })
    }

    @Test
    fun `deleted compare widgets lose their settings and the profile store is not touched`() {
        runBlocking {
            compareConfigs.save(5, CompareWidgetConfig())
            configs.save(5, WidgetConfig(playerId = "9"))
        }

        compareReceiver.withBroadcast()

        compareReceiver.onDeleted(context, intArrayOf(5))

        awaitUntil("the compare settings to be gone") { compareConfigs.get(5) == null }
        assertNotNull(runBlocking { configs.get(5) })
    }

    private companion object {
        const val AWAIT_MILLIS = 10_000L
        const val POLL_MILLIS = 10L
    }
}
