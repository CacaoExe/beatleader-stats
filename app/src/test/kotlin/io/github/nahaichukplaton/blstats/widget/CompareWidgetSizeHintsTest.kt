package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompareWidgetSizeHintsTest {
    private val config = CompareWidgetConfig()

    private fun hints(config: CompareWidgetConfig, w: Int, h: Int) =
        compareSizeHints(config, CompareWidgetState.NoPin, DpSize(w.dp, h.dp), fontScale = 1f)

    @Test
    fun `a roomy size has nothing to warn about`() {
        assertTrue(hints(config, 360, 270).isEmpty)
    }

    @Test
    fun `a 2x1 reports what does not fit even without data yet`() {
        val hints = hints(config, 180, 90)

        assertTrue(CompareOption.Names in hints.hiddenRows)
        assertTrue(CompareOption.LastScore in hints.hiddenRows)
        assertFalse(CompareOption.PpDifference in hints.hiddenRows)
        assertFalse(CompareOption.Wins in hints.hiddenRows)
    }

    @Test
    fun `hidden rows follow the order of the toggles`() {
        val rows = hints(config, 180, 90).hiddenRows

        assertEquals(CompareOption.entries.filter { it in rows }, rows)
    }

    @Test
    fun `a switched off option that would fit is offered`() {
        val off = config.copy(showWins = false)

        assertTrue(CompareOption.Wins in hints(off, 180, 90).fits)
    }

    @Test
    fun `an option that does not fit is not offered`() {
        val off = config.copy(showNames = false)

        assertFalse(CompareOption.Names in hints(off, 180, 90).fits)
    }

    @Test
    fun `an option that would push a shown row out is not offered`() {
        // 3x2: без аватаров последний скор входит, с аватарами (они выше по приоритету) уже нет.
        val off = config.copy(showAvatars = false, showWeeklyChange = false)

        assertTrue(CompareOption.LastScore !in hints(off, 270, 180).hiddenRows)
        assertFalse(CompareOption.Avatars in hints(off, 270, 180).fits)
    }

    @Test
    fun `names fit a 3x1 once the difference is squeezed`() {
        val off = config.copy(showNames = false, showWins = false)

        assertTrue(CompareOption.Names in hints(off, 270, 90).fits)
    }

    @Test
    fun `names are not offered on a 3x1 when they would push the wins out`() {
        val off = config.copy(showNames = false)

        assertFalse(CompareOption.Names in hints(off, 270, 90).fits)
    }

    @Test
    fun `layoutOnly ignores colours and opacity`() {
        val dark = config.copy(background = WidgetBackground.Dark, backgroundOpacity = 0.3f)

        assertEquals(config.layoutOnly(), dark.layoutOnly())
    }
}
