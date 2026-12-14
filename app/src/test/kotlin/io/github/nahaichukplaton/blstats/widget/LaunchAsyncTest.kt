package io.github.nahaichukplaton.blstats.widget

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class LaunchAsyncTest {
    private val uncaught = mutableListOf<Throwable>()
    private var previousHandler: Thread.UncaughtExceptionHandler? = null
    private var finished = 0

    // A failure that reaches the thread's handler is what would kill the process on a device.
    @Before
    fun catchUncaught() {
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
    }

    @After
    fun restoreHandler() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    }

    private fun guarded(block: suspend () -> Unit) = runGuarded(Dispatchers.Unconfined, { finished++ }, block)

    @Test
    fun `the work runs and the broadcast is finished`() = runBlocking {
        var done = false

        guarded { done = true }.join()

        assertTrue(done)
        assertEquals(1, finished)
        assertTrue(uncaught.isEmpty())
    }

    @Test
    fun `a storage failure does not escape and the broadcast is still finished`() = runBlocking {
        val job = guarded { throw IOException("no space left on device") }
        job.join()

        assertTrue("escaped: $uncaught", uncaught.isEmpty())
        assertEquals(1, finished)
        assertTrue(job.isCompleted && !job.isCancelled)
    }

    @Test
    fun `a cancellation is not swallowed but the broadcast is still finished`() = runBlocking {
        val job = guarded { throw CancellationException("cancelled") }
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(1, finished)
        assertTrue(uncaught.isEmpty())
    }
}
