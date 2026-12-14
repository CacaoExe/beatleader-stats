package io.github.nahaichukplaton.blstats.feature.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AxisStepTest {
    @Test
    fun `step is 1, 2 or 5 times a power of ten`() {
        assertEquals(5000.0, niceStep(15000.0))
        assertEquals(500.0, niceStep(2300.0))
        assertEquals(10.0, niceStep(40.0))
    }

    @Test
    fun `degenerate range still gives a positive step`() {
        assertEquals(1.0, niceStep(0.0))
    }

    @Test
    fun `bounds are rounded outwards to multiples of the step`() {
        assertEquals(5000.0..25000.0, axisBounds(6892.0, 21892.0))
        // Ранг откладывается со знаком минус.
        assertEquals(-25000.0..-5000.0, axisBounds(-21892.0, -6892.0))
    }

    @Test
    fun `flat data still gets a non-empty axis`() {
        val bounds = axisBounds(8000.0, 8000.0)
        assert(bounds.start < bounds.endInclusive)
    }
}
