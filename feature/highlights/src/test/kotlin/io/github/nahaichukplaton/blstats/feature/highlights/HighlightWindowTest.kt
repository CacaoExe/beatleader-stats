package io.github.nahaichukplaton.blstats.feature.highlights

import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class HighlightWindowTest {
    @Test
    fun `replay fragment lasts as long as the preview`() {
        val window = PreviewWindow(start = 52.5.seconds, duration = 70.5.seconds)

        assertEquals(70.5.seconds, window.replayLength)
        assertEquals(123.seconds, window.replayEnd)
    }

    @Test
    fun `missing preview duration falls back to ten seconds`() {
        val window = PreviewWindow(start = 12.seconds, duration = Duration.ZERO)

        assertEquals(10.seconds, window.replayLength)
        assertEquals(22.seconds, window.replayEnd)
    }
}
