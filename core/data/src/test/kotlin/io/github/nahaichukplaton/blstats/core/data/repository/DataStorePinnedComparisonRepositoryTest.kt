package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.IOException

class DataStorePinnedComparisonRepositoryTest {
    private val store = InMemoryPreferences()
    private val repository = DataStorePinnedComparisonRepository(store, RecordingDataLog())

    @Test
    fun `nothing is pinned by default`() = runTest {
        assertNull(repository.pinned.first())
    }

    @Test
    fun `pinned pair is stored, replaced and cleared`() = runTest {
        repository.pin("1", "2")
        assertEquals(PinnedComparison("1", "2"), repository.pinned.first())

        repository.pin("3", "4")
        assertEquals(PinnedComparison("3", "4"), repository.pinned.first())

        repository.unpin()
        assertNull(repository.pinned.first())
    }

    @Test
    fun `ids are trimmed`() = runTest {
        repository.pin(" 1 ", "2")

        assertEquals(PinnedComparison("1", "2"), repository.pinned.first())
    }

    @Test
    fun `blank or equal ids leave the pinned pair unchanged`() = runTest {
        repository.pin("1", "2")

        repository.pin("", "2")
        repository.pin("1", "")
        repository.pin("1", "  ")
        repository.pin("1", "1")

        assertEquals(PinnedComparison("1", "2"), repository.pinned.first())
    }

    @Test
    fun `stored equal ids read as nothing pinned`() = runTest {
        store.edit {
            it[stringPreferencesKey("pinned_comparison_a")] = "1"
            it[stringPreferencesKey("pinned_comparison_b")] = " 1 "
        }

        assertNull(repository.pinned.first())
    }

    @Test
    fun `stored ids are trimmed on read`() = runTest {
        store.edit {
            it[stringPreferencesKey("pinned_comparison_a")] = " 1 "
            it[stringPreferencesKey("pinned_comparison_b")] = "2  "
        }

        assertEquals(PinnedComparison("1", "2"), repository.pinned.first())
    }

    @Test
    fun `half written pair reads as nothing pinned`() = runTest {
        store.edit { it[stringPreferencesKey("pinned_comparison_a")] = "1" }

        assertNull(repository.pinned.first())
    }

    @Test
    fun `failed writes are logged and do not throw`() = runTest {
        val log = RecordingDataLog()
        val failing = DataStorePinnedComparisonRepository(WriteFailingPreferences(IOException("disk is full")), log)

        failing.pin("1", "2")
        failing.unpin()

        assertEquals(2, log.warnings.size)
    }
}
