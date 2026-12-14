package io.github.nahaichukplaton.blstats.core.model

enum class ComparisonSide { A, B }

/**
 * Скоры двух игроков на одной карте. Хотя бы один из скоров должен быть задан.
 *
 * Карту «выигрывает» игрок с большей точностью: PP у нерейтинговых карт равен нулю и для сравнения не годится.
 */
data class MapComparison(
    val map: MapInfo,
    val difficulty: MapDifficulty,
    val scoreA: Score?,
    val scoreB: Score?,
) {
    val key: LeaderboardKey get() = LeaderboardKey(map.hash, difficulty.difficulty, difficulty.mode)

    /** Карту играли оба игрока. */
    val isCommon: Boolean get() = scoreA != null && scoreB != null

    /** Разница точности A − B; `null`, если карту играл только один. */
    val accuracyDiff: Double?
        get() = if (scoreA != null && scoreB != null) scoreA.accuracy - scoreB.accuracy else null

    /** Победитель на карте; `null` при равной точности или если карту играл только один. */
    val winner: ComparisonSide?
        get() {
            val diff = accuracyDiff ?: return null
            return when {
                diff > 0 -> ComparisonSide.A
                diff < 0 -> ComparisonSide.B
                else -> null
            }
        }
}

/** Результат сравнения двух игроков. [maps] может включать карты, которые играл только один из них. */
data class ComparisonResult(
    val playerA: Player,
    val playerB: Player,
    val maps: List<MapComparison>,
) {
    val commonMaps: List<MapComparison> get() = maps.filter { it.isCommon }

    val winsA: Int get() = maps.count { it.winner == ComparisonSide.A }

    val winsB: Int get() = maps.count { it.winner == ComparisonSide.B }

    val ties: Int get() = commonMaps.count { it.winner == null }
}
