package io.github.nahaichukplaton.blstats.feature.scores.details

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

class MistakeSegmentsTest {
    @Test
    fun `non-zero counts are highlighted and order is kept`() {
        val segments = mistakeSegments(
            items = listOf("Misses" to 1, "Bad cuts" to 1, "Bombs" to 0, "Walls" to 0, "Pauses" to 0),
            locale = Locale.US,
        )

        assertEquals(
            listOf(
                MistakeSegment("Misses", "1", highlighted = true),
                MistakeSegment("Bad cuts", "1", highlighted = true),
                MistakeSegment("Bombs", "0", highlighted = false),
                MistakeSegment("Walls", "0", highlighted = false),
                MistakeSegment("Pauses", "0", highlighted = false),
            ),
            segments,
        )
    }

    @Test
    fun `counts are formatted for the locale`() {
        val segment = mistakeSegments(listOf("Misses" to 1234), Locale.US).single()

        assertEquals("1,234", segment.value)
    }
}
