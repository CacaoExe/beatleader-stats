package io.github.nahaichukplaton.blstats.core.model

import kotlin.time.Duration

/**
 * Подробная статистика одного скора (скорстаты BeatLeader).
 *
 * @property gridAccuracy средние очки за разрез (0–115) по ячейкам сетки 4×3, 12 значений в порядке ответа API.
 * @property fcAccuracy точность, которая была бы при фулл-комбо; доля от 0 до 1.
 * @property accuracyGraph точность по ходу карты, одно значение на секунду; доля от 0 до 1.
 * @property failTime момент фейла; `null`, если карта пройдена.
 */
data class ScoreStats(
    val left: HandStats,
    val right: HandStats,
    val gridAccuracy: List<Double>,
    val fcAccuracy: Double,
    val accuracyGraph: List<Double>,
    val maxCombo: Int,
    val pauseCount: Int,
    val pauseDuration: Duration,
    val won: Boolean,
    val failTime: Duration?,
) {
    companion object {
        const val GRID_COLUMNS = 4
        const val GRID_ROWS = 3
    }
}

/**
 * Статистика одной руки.
 *
 * @property averageCut средние очки за разрез, от 0 до 115 — не точность.
 * @property timing среднее отклонение момента удара, секунды.
 * @property preswing средний замах до удара; 1.0 — полный.
 * @property postswing среднее доведение после удара; 1.0 — полное.
 */
data class HandStats(
    val averageCut: Double,
    val misses: Int,
    val badCuts: Int,
    val bombCuts: Int,
    val timing: Double,
    val preswing: Double,
    val postswing: Double,
)
