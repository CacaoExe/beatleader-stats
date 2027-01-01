package io.github.nahaichukplaton.blstats.feature.maps.events

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

class EventScoreTest {
    @Test
    fun `fraction is written only when there is one`() {
        val shown = listOf(0.0, 100.0, 124.0, 1240.0, 124.5, 124.25, 124.001).map { formatShort(it, Locale.US) }

        assertEquals(listOf("0", "100", "124", "1,240", "124.5", "124.25", "124"), shown)
    }
}
