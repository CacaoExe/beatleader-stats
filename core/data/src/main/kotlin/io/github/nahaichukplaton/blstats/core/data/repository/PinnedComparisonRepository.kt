package io.github.nahaichukplaton.blstats.core.data.repository

import kotlinx.coroutines.flow.Flow

/** Закреплённая пара игроков для быстрого сравнения. */
data class PinnedComparison(val playerAId: String, val playerBId: String)

interface PinnedComparisonRepository {
    /** Закреплённая пара или `null`, если ничего не закреплено. */
    val pinned: Flow<PinnedComparison?>

    /** Закрепляет пару. Пустой ID или два одинаковых ID ничего не меняют. */
    suspend fun pin(playerAId: String, playerBId: String)

    suspend fun unpin()
}
