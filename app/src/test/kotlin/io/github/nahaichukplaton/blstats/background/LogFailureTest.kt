package io.github.nahaichukplaton.blstats.background

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class LogFailureTest {
    @Test
    fun `a result is returned as it is`() = runBlocking {
        assertEquals(42, logFailure("test", "computing") { 42 })
    }

    @Test
    fun `a failure becomes null instead of an exception`() = runBlocking {
        assertNull(logFailure<Int>("test", "computing") { throw IOException("no space left on device") })
    }

    @Test
    fun `a cancellation is not swallowed`() = runBlocking {
        val result = runCatching { logFailure<Int>("test", "computing") { throw CancellationException("cancelled") } }

        assertTrue(result.exceptionOrNull() is CancellationException)
    }
}
