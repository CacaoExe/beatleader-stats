package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class StorageGuardTest {
    private val log = RecordingDataLog()

    @Test
    fun `a failing block becomes Failure with the message and is logged`() {
        val failure = IllegalStateException("database or disk is full")

        val result = log.guardStorage<Unit>("store things") { throw failure }

        assertEquals(DataResult.Failure(DataError.Unknown("database or disk is full")), result)
        assertEquals(listOf("Could not store things" to failure), log.warnings)
    }

    @Test
    fun `cancellation passes through the guard`() {
        assertThrows(CancellationException::class.java) {
            log.guardStorage<Unit>("store things") { throw CancellationException("cancelled") }
        }
        assertEquals(emptyList<Pair<String, Throwable>>(), log.warnings)
    }

    @Test
    fun `best effort logs a failure and lets cancellation through`() {
        log.bestEffort("cache things") { throw IllegalStateException("disk is full") }
        assertEquals(1, log.warnings.size)

        assertThrows(CancellationException::class.java) {
            log.bestEffort("cache things") { throw CancellationException("cancelled") }
        }
        assertEquals(1, log.warnings.size)
    }

    @Test
    fun `an edit failing with IOException is logged and other errors are not swallowed`() = runTest {
        WriteFailingPreferences(IOException("disk is full")).editOrLog(log, "store a setting") { }
        assertEquals(1, log.warnings.size)

        val bug = IllegalStateException("bug")
        val storage = WriteFailingPreferences(bug)
        val thrown = runCatching { storage.editOrLog(log, "store a setting") { } }.exceptionOrNull()
        assertTrue(thrown === bug, "expected the bug to pass through but was $thrown")
    }
}
