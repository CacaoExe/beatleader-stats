package io.github.nahaichukplaton.blstats.core.designsystem.theme

import io.github.nahaichukplaton.blstats.core.model.Difficulty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class ExtendedColorsTest {
    @Test
    fun `every difficulty has its own color`() {
        val colors = Difficulty.entries.map { BlStatsExtendedColors.difficulty(it) }
        assertEquals(Difficulty.entries.size, colors.toSet().size)
    }

    @Test
    fun `difficulty colors are opaque`() {
        Difficulty.entries
            .map { BlStatsExtendedColors.difficulty(it) }
            .forEach { assertEquals(1f, it.alpha) }
    }

    @Test
    fun `positive and negative colors differ`() {
        assertNotEquals(BlStatsExtendedColors.positive, BlStatsExtendedColors.negative)
    }
}
