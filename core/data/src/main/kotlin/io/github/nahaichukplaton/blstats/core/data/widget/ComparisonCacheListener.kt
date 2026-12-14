package io.github.nahaichukplaton.blstats.core.data.widget

/**
 * Сообщает, что экран «Сравнение» закончил считать пару: кэш (топы, скоры на картах) изменился. Главный потребитель —
 * виджет сравнения, у которого счёт побед берётся только из кэша.
 */
fun interface ComparisonCacheListener {
    suspend fun onComparisonCached(playerAId: String, playerBId: String)
}
