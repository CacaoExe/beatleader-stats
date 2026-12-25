package io.github.nahaichukplaton.blstats.background

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Разовая проверка и то, что она не теряется, пока предыдущая выполняется. Состояние RUNNING настоящее: воркер
 * ждёт [gate], а WorkManager работает на настоящих потоках (синхронный исполнитель повесил бы тест).
 */
@RunWith(RobolectricTestRunner::class)
class CheckNowTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val gate = CompletableDeferred<Unit>()
    private lateinit var executor: ExecutorService
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: WorkScheduler

    @Before
    fun setUp() {
        executor = Executors.newFixedThreadPool(THREADS)
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? =
                if (workerClassName == CheckWorker::class.java.name) {
                    GateWorker(appContext, workerParameters, gate)
                } else {
                    null
                }
        }
        val configuration = Configuration.Builder().setExecutor(executor).setWorkerFactory(factory).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        scheduler = WorkScheduler(
            workManager,
            FakeWidgetController(),
            FakeNotificationSettingsRepository(),
            FakeMyProfileRepository(null),
            FakePinnedComparisonRepository(),
            FakeThemeRepository(),
            FakeAlertNotifier(),
            testProfileReminder(),
            Dispatchers.Unconfined,
        )
    }

    @After
    fun tearDown() {
        gate.complete(Unit)
        workManager.cancelAllWork()
        executor.shutdownNow()
    }

    /** Состояния работ под именем разовой проверки, пока они не удовлетворят [condition] (или 10 с). */
    private fun awaitStates(condition: (List<WorkInfo.State>) -> Boolean): List<WorkInfo.State> = runBlocking {
        withTimeout(TIMEOUT_MILLIS) {
            workManager.getWorkInfosForUniqueWorkFlow(WorkScheduler.NOW_NAME)
                .map { infos -> infos.map { it.state } }
                .first(condition)
        }
    }

    private fun states(): List<WorkInfo.State> = awaitStates { true }

    /** Ставит проверку и доводит её до RUNNING: условия выполнены, воркер стоит на [gate]. */
    private fun startRunningCheck() {
        runBlocking { scheduler.checkNow() }
        val id = runBlocking {
            workManager.getWorkInfosForUniqueWorkFlow(WorkScheduler.NOW_NAME).first().single().id
        }
        WorkManagerTestInitHelper.getTestDriver(context)?.setAllConstraintsMet(id)
        awaitStates { it == listOf(WorkInfo.State.RUNNING) }
    }

    @Test
    fun `a request while a check is running is queued right after it`() {
        startRunningCheck()

        runBlocking { scheduler.checkNow() }

        assertEquals(setOf(WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED), states().toSet())
        assertEquals(2, states().size)
    }

    @Test
    fun `the queued request runs once the running check is done`() {
        startRunningCheck()
        runBlocking { scheduler.checkNow() }

        gate.complete(Unit)

        val finished = awaitStates { WorkInfo.State.ENQUEUED in it }
        assertEquals(setOf(WorkInfo.State.SUCCEEDED, WorkInfo.State.ENQUEUED), finished.toSet())
        assertEquals(2, finished.size)
    }

    @Test
    fun `a caller cancelled in the middle of a request does not lose the check`() = runBlocking {
        // ATOMIC: корутина уже отменена к моменту, когда начнёт работать, но тело всё равно стартует. runBlocking
        // не даст ей начать, пока тест не дойдёт до join, так что порядок не зависит от потоков.
        val caller = launch(start = CoroutineStart.ATOMIC) { scheduler.checkNow() }
        caller.cancel()
        caller.join()

        assertEquals(listOf(WorkInfo.State.ENQUEUED), states())
    }

    @Test
    fun `repeated requests while a check is running leave exactly one waiting`() {
        startRunningCheck()

        repeat(REPEATS) { runBlocking { scheduler.checkNow() } }

        assertEquals(1, states().count { it == WorkInfo.State.BLOCKED })
        assertEquals(2, states().size)
    }

    @Test
    fun `repeated requests while a check waits for the network leave one`() {
        repeat(REPEATS) { runBlocking { scheduler.checkNow() } }

        assertEquals(listOf(WorkInfo.State.ENQUEUED), states())
    }

    @Test
    fun `a request after the previous check finished is queued as usual`() {
        startRunningCheck()
        gate.complete(Unit)
        awaitStates { it == listOf(WorkInfo.State.SUCCEEDED) }

        runBlocking { scheduler.checkNow() }

        assertEquals(1, states().count { it == WorkInfo.State.ENQUEUED })
    }

    /** Воркер вместо [CheckWorker]: стоит, пока тест не откроет [gate]. */
    private class GateWorker(
        context: Context,
        params: WorkerParameters,
        private val gate: CompletableDeferred<Unit>,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            gate.await()
            return Result.success()
        }
    }

    private companion object {
        const val THREADS = 4
        const val TIMEOUT_MILLIS = 10_000L
        const val REPEATS = 3
    }
}
