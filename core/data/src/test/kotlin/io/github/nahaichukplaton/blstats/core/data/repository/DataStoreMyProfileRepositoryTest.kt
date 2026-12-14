package io.github.nahaichukplaton.blstats.core.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.IOException

class DataStoreMyProfileRepositoryTest {
    private val repository = DataStoreMyProfileRepository(InMemoryPreferences(), RecordingDataLog())

    @Test
    fun `nothing is pinned by default`() = runTest {
        assertNull(repository.myPlayerId.first())
    }

    @Test
    fun `pinned player id is stored and can be replaced`() = runTest {
        repository.setMyPlayerId("76561190000000001")
        assertEquals("76561190000000001", repository.myPlayerId.first())

        repository.setMyPlayerId("76561190000000002")
        assertEquals("76561190000000002", repository.myPlayerId.first())
    }

    @Test
    fun `null or blank id unpins the profile`() = runTest {
        repository.setMyPlayerId("76561190000000001")
        repository.setMyPlayerId(null)
        assertNull(repository.myPlayerId.first())

        repository.setMyPlayerId("76561190000000001")
        repository.setMyPlayerId("  ")
        assertNull(repository.myPlayerId.first())
    }

    @Test
    fun `id is trimmed before saving`() = runTest {
        repository.setMyPlayerId(" 76561190000000001 ")

        assertEquals("76561190000000001", repository.myPlayerId.first())
    }

    @Test
    fun `a failed write is logged and does not throw`() = runTest {
        val log = RecordingDataLog()

        DataStoreMyProfileRepository(WriteFailingPreferences(IOException("disk is full")), log).setMyPlayerId("1")

        assertEquals(1, log.warnings.size)
    }
}
