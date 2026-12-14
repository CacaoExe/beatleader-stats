package io.github.nahaichukplaton.blstats.core.data.repository

/**
 * Кэш данных на устройстве: база с игроками, скорами и картами и HTTP-кэш.
 *
 * Настройки и закреплённый профиль лежат в DataStore и при очистке не пропадают.
 */
interface CacheRepository {
    /** Сколько места на диске занимает кэш, в байтах. */
    suspend fun cacheSizeBytes(): Long

    /** Удаляет всё закэшированное. Экраны загрузят данные из сети заново. */
    suspend fun clearCache()
}
