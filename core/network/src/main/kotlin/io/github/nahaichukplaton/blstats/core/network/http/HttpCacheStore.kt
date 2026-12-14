package io.github.nahaichukplaton.blstats.core.network.http

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.Cache

/** Дисковый HTTP-кэш общего клиента: размер и очистка для экрана настроек. */
interface HttpCacheStore {
    /** Сколько байт занимают закэшированные ответы. */
    suspend fun sizeBytes(): Long

    /** Удаляет все закэшированные ответы. Следующие запросы пойдут в сеть. */
    suspend fun clear()
}

internal class OkHttpCacheStore(
    private val cache: Cache,
    private val ioDispatcher: CoroutineDispatcher,
) : HttpCacheStore {
    override suspend fun sizeBytes(): Long = withContext(ioDispatcher) { cache.size() }

    override suspend fun clear() = withContext(ioDispatcher) { cache.evictAll() }
}
