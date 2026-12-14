package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test

class BlStatsHalvesArrangementTest {
    private val arrangement = BlStatsHalvesArrangement(spacing = 24.dp)

    /** Плотность 1, поэтому dp равны px; ширина строки 300. */
    private fun arrange(vararg sizes: Int, direction: LayoutDirection = LayoutDirection.Ltr): IntArray {
        val positions = IntArray(sizes.size)
        with(arrangement) { Density(1f).arrange(300, sizes, direction, positions) }
        return positions
    }

    @Test
    fun `second item starts right after the middle when it fits its half`() {
        assertArrayEquals(intArrayOf(0, 162), arrange(100, 80))
    }

    @Test
    fun `second item moves towards the first only as far as it needs`() {
        assertArrayEquals(intArrayOf(0, 150), arrange(100, 150))
    }

    @Test
    fun `second item never gets closer than the gap`() {
        assertArrayEquals(intArrayOf(0, 124), arrange(100, 200))
    }

    @Test
    fun `single item stays at the start`() {
        assertArrayEquals(intArrayOf(0), arrange(100))
        assertArrayEquals(intArrayOf(200), arrange(100, direction = LayoutDirection.Rtl))
    }

    @Test
    fun `positions are mirrored in right to left layout`() {
        assertArrayEquals(intArrayOf(200, 58), arrange(100, 80, direction = LayoutDirection.Rtl))
        assertArrayEquals(intArrayOf(200, 0), arrange(100, 150, direction = LayoutDirection.Rtl))
    }
}
