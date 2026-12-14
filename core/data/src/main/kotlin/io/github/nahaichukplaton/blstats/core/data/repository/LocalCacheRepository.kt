package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.DatabaseCacheStore
import io.github.nahaichukplaton.blstats.core.network.http.HttpCacheStore
import javax.inject.Inject

internal class LocalCacheRepository @Inject constructor(
    private val database: DatabaseCacheStore,
    private val httpCache: HttpCacheStore,
) : CacheRepository {
    override suspend fun cacheSizeBytes(): Long = database.sizeBytes() + httpCache.sizeBytes()

    override suspend fun clearCache() {
        database.clear()
        httpCache.clear()
    }
}
