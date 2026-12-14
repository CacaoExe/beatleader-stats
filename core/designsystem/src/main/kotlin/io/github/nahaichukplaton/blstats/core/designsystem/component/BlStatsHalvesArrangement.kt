package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Расстановка двух крупных значений в строке `FlowRow`: второе начинается сразу за серединой,
 * а если не помещается в свою половину — сдвигается к первому ровно настолько, насколько нужно.
 *
 * Элементам не нужен `weight(1f)`: они сохраняют свою ширину, а если вдвоём не помещаются, `FlowRow`
 * переносит второй целиком. Рассчитана не больше чем на два элемента, поэтому у `FlowRow` задаётся
 * `maxItemsInEachRow = 2`.
 *
 * @param spacing наименьший промежуток между элементами; `FlowRow` учитывает его при переносе.
 */
class BlStatsHalvesArrangement(override val spacing: Dp) : Arrangement.Horizontal {
    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray,
    ) {
        val gap = spacing.roundToPx()
        sizes.forEachIndexed { index, size ->
            val start = if (index == 0) {
                0
            } else {
                maxOf(sizes[0] + gap, minOf((totalSize + gap) / 2, totalSize - size))
            }
            outPositions[index] = if (layoutDirection == LayoutDirection.Ltr) start else totalSize - start - size
        }
    }
}
