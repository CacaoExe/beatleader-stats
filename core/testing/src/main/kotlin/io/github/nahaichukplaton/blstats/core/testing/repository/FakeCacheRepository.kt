package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.repository.CacheRepository

/** [CacheRepository] в памяти: очистка обнуляет размер и считается в [clearCount]. */
class FakeCacheRepository(var sizeBytes: Long = 0) : CacheRepository {
    var clearCount = 0
        private set

    override suspend fun cacheSizeBytes(): Long = sizeBytes

    /** Если задан, `clearCache` бросает его, как сбой базы. */
    var failure: Throwable? = null

    override suspend fun clearCache() {
        failure?.let { throw it }
        clearCount++
        sizeBytes = 0
    }
}
