package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Точка истории клана.
 *
 * @property capturedMapsCount сколько карт было захвачено.
 * @property rankedPoolPercentCaptured доля захваченных карт от всех рейтинговых, от 0 до 1.
 */
data class ClanHistoryPoint(
    val timestamp: Instant,
    val pp: Double,
    val capturedMapsCount: Int,
    val rankedPoolPercentCaptured: Double,
)
