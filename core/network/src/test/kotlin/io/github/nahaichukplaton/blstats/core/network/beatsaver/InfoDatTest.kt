package io.github.nahaichukplaton.blstats.core.network.beatsaver

import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.network.fixture
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class InfoDatTest {
    @Test
    fun `v2 with integer numbers`() {
        val window = parsePreviewWindow(fixture("info-dat/v2.0.0-1a0b6.Info.dat"))

        assertEquals(PreviewWindow(start = 12.seconds, duration = 10.seconds), window)
    }

    @Test
    fun `v2 with fractional numbers`() {
        val window = parsePreviewWindow(fixture("info-dat/v2.1.0-55b6d.Info.dat"))

        assertEquals(PreviewWindow(start = 194.seconds, duration = 18.seconds), window)
    }

    @Test
    fun `v4 reads the window from the audio object`() {
        val window = parsePreviewWindow(fixture("info-dat/v4.0.0-synthetic.Info.dat"))

        assertEquals(PreviewWindow(start = 42_500.milliseconds, duration = 12_250.milliseconds), window)
    }

    @Test
    fun `missing preview fields are zero`() {
        val expected = PreviewWindow(start = Duration.ZERO, duration = Duration.ZERO)

        assertEquals(expected, parsePreviewWindow("""{"_version": "2.0.0", "_songName": "x"}"""))
        assertEquals(expected, parsePreviewWindow("""{"version": "4.0.0", "audio": {"bpm": 120}}"""))
    }

    @Test
    fun `non-numeric and negative values are zero`() {
        val window = parsePreviewWindow("""{"_previewStartTime": "soon", "_previewDuration": -3}""")

        assertEquals(PreviewWindow(start = Duration.ZERO, duration = Duration.ZERO), window)
    }

    @Test
    fun `leading byte order mark is ignored`() {
        val window = parsePreviewWindow("\uFEFF" + """{"_previewStartTime": 5, "_previewDuration": 7.5}""")

        assertEquals(PreviewWindow(start = 5.seconds, duration = 7_500.milliseconds), window)
    }

    @Test
    fun `text that is not a json object is null`() {
        assertNull(parsePreviewWindow("not json at all"))
        assertNull(parsePreviewWindow("[1, 2, 3]"))
        assertNull(parsePreviewWindow(""))
    }
}
