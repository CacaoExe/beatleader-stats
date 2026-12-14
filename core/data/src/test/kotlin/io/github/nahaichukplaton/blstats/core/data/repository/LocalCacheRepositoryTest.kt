package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.DatabaseCacheStore
import io.github.nahaichukplaton.blstats.core.network.http.HttpCacheStore
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LocalCacheRepositoryTest {
    private val database = FakeStore(sizeBytes = 1024)
    private val http = FakeStore(sizeBytes = 300)
    private val repository = LocalCacheRepository(database, http)

    @Test
    fun `size is the database plus the http cache`() = runTest {
        assertEquals(1324L, repository.cacheSizeBytes())
    }

    @Test
    fun `clearing empties both the database and the http cache`() = runTest {
        repository.clearCache()

        assertTrue(database.cleared)
        assertTrue(http.cleared)
        assertEquals(0L, repository.cacheSizeBytes())
    }
}

private class FakeStore(private var sizeBytes: Long) : DatabaseCacheStore, HttpCacheStore {
    var cleared = false
        private set

    override suspend fun sizeBytes(): Long = sizeBytes

    override suspend fun clear() {
        cleared = true
        sizeBytes = 0
    }
}
