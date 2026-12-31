package io.github.nahaichukplaton.blstats.feature.maps.list

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class StarsRangeTest {
    @Test
    fun `edges of the slider mean no limit`() {
        assertNull(StarsRange.All.lowerBound)
        assertNull(StarsRange.All.upperBound)
        assertEquals(8.0, StarsRange(8, StarsRange.Max).lowerBound)
        assertNull(StarsRange(8, StarsRange.Max).upperBound)
        assertNull(StarsRange(0, 10).lowerBound)
        assertEquals(10.0, StarsRange(0, 10).upperBound)
    }

    @Test
    fun `ends never meet`() {
        val range = StarsRange(8, 10)

        assertEquals(StarsRange(9, 10), range.movedTo(10, 10))
        assertEquals(StarsRange(8, 9), range.movedTo(8, 8))
        assertEquals(StarsRange(14, 15), StarsRange.All.movedTo(15, 15))
        assertEquals(StarsRange(0, 1), StarsRange.All.movedTo(0, 0))
        assertEquals(StarsRange(5, 12), range.movedTo(5, 12))
    }
}
