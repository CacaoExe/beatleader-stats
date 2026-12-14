package io.github.nahaichukplaton.blstats.core.designsystem.theme

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BlStatsPaletteTest {
    @Test
    fun saberPaletteKeepsTheCurrentLook() {
        assertTrue(SaberPalette.background is PaletteBackground.Image)
        assertEquals(SaberRed, SaberPalette.accentStart)
        assertEquals(SaberBlue, SaberPalette.accentEnd)
    }

    @Test
    fun duskPaletteHasAGradientBackground() {
        assertTrue(DuskPalette.background is PaletteBackground.VerticalGradient)
    }

    @Test
    fun gradientBackgroundsListAllTheirColoursAsBrightSpots() {
        val gradients = AllPalettes.mapNotNull { palette ->
            val colors = when (val background = palette.background) {
                is PaletteBackground.VerticalGradient -> background.colors
                is PaletteBackground.DiagonalGradient -> background.colors
                is PaletteBackground.RadialGlow -> background.colors
                is PaletteBackground.Image -> null
            }
            colors?.let { palette to it }
        }
        assertTrue(gradients.size >= 3)
        gradients.forEach { (palette, colors) ->
            assertTrue(palette.backgroundBrightSpots.containsAll(colors))
        }
    }

    @Test
    fun newPalettesAreRegistered() {
        assertTrue(ToxicPalette in AllPalettes)
        assertTrue(SakuraPalette in AllPalettes)
    }
}
