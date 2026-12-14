package io.github.nahaichukplaton.blstats.widget

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.designsystem.theme.DuskPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val MIN_CONTRAST = 4.5f
private const val LUMINANCE_OFFSET = 0.05f
private const val MID_LUMINANCE = 0.5f

class WidgetStyleTest {
    private val dynamic = darkColorScheme(surface = Color(0xFF101820), onSurface = Color(0xFFEEF2F5))

    @Test
    fun `the app theme background is a gradient of the palette with the chosen opacity`() {
        val config = WidgetConfig(background = WidgetBackground.AppTheme, backgroundOpacity = 0.5f)

        val saber = widgetBackdrop(config.appearance, SaberPalette, null) as WidgetBackdrop.Gradient
        val dusk = widgetBackdrop(config.appearance, DuskPalette, null) as WidgetBackdrop.Gradient

        assertEquals(0.5f, saber.alpha)
        assertNotEquals(saber.start, saber.end)
        assertNotEquals(saber.start, dusk.start)
    }

    @Test
    fun `dark is the app surface with opacity and transparent has no backdrop`() {
        val darkConfig = WidgetConfig(background = WidgetBackground.Dark, backgroundOpacity = 0.4f)
        val dark = widgetBackdrop(darkConfig.appearance, SaberPalette, null)
        val transparent = WidgetConfig(background = WidgetBackground.Transparent)
        val clear = widgetBackdrop(transparent.appearance, SaberPalette, null)

        assertEquals(
            WidgetBackdrop.Solid(SaberPalette.colorScheme.surfaceContainer.copy(alpha = 0.4f)),
            dark,
        )
        assertEquals(WidgetBackdrop.None, clear)
    }

    @Test
    fun `transparent uses light text`() {
        val transparent = WidgetConfig(background = WidgetBackground.Transparent)
        val colors = widgetColors(transparent.appearance, SaberPalette, null)

        assertEquals(Color.White, colors.text)
    }

    @Test
    fun `transparent with dark text uses dark colours for text and both trends`() {
        val light = widgetColors(WidgetConfig(background = WidgetBackground.Transparent).appearance, SaberPalette, null)
        val dark = widgetColors(
            WidgetConfig(
                background = WidgetBackground.Transparent,
                transparentText = WidgetTransparentText.Dark,
            ).appearance,
            SaberPalette,
            null,
        )

        assertEquals(WidgetTransparentText.Light, WidgetConfig().transparentText)
        assertNotEquals(light.text, dark.text)
        assertNotEquals(light.up, dark.up)
        assertNotEquals(light.down, dark.down)
        assertNotEquals(light.muted, dark.muted)
    }

    @Test
    fun `dark text and both trends are readable on the light preview wallpaper`() {
        val config = WidgetConfig(
            background = WidgetBackground.Transparent,
            transparentText = WidgetTransparentText.Dark,
        )
        val dark = widgetColors(config.appearance, SaberPalette, null)

        previewWallpaper(config.appearance).forEach { wallpaper ->
            mapOf("text" to dark.text, "muted" to dark.muted, "up" to dark.up, "down" to dark.down)
                .forEach { (name, color) ->
                    val ratio = contrast(color, wallpaper)
                    assertTrue(ratio >= MIN_CONTRAST, "$name on $wallpaper has contrast $ratio, needs $MIN_CONTRAST")
                }
        }
    }

    /** Контраст по WCAG: (L1 + 0,05) / (L2 + 0,05), светлый цвет в числителе. */
    private fun contrast(first: Color, second: Color): Float {
        val light = maxOf(first.luminance(), second.luminance())
        val dark = minOf(first.luminance(), second.luminance())
        return (light + LUMINANCE_OFFSET) / (dark + LUMINANCE_OFFSET)
    }

    @Test
    fun `the text colour option is ignored on other backgrounds`() {
        val base = WidgetConfig(background = WidgetBackground.Dark)

        assertEquals(
            widgetColors(base.appearance, SaberPalette, null),
            widgetColors(base.copy(transparentText = WidgetTransparentText.Dark).appearance, SaberPalette, null),
        )
    }

    @Test
    fun `the preview wallpaper is dark for light text and light for dark text`() {
        val transparent = WidgetConfig(background = WidgetBackground.Transparent)
        val lightText = previewWallpaper(transparent.appearance)
        val darkText = previewWallpaper(transparent.copy(transparentText = WidgetTransparentText.Dark).appearance)

        assertTrue(lightText.all { it.luminance() < MID_LUMINANCE })
        assertTrue(darkText.all { it.luminance() > MID_LUMINANCE })
        // Other backgrounds ignore the option, so the wallpaper stays as it was.
        val dark = WidgetConfig(background = WidgetBackground.Dark, transparentText = WidgetTransparentText.Dark)
        assertEquals(lightText, previewWallpaper(dark.appearance))
    }

    @Test
    fun `material you takes the dynamic scheme and falls back to dark without one`() {
        val config = WidgetConfig(background = WidgetBackground.MaterialYou, backgroundOpacity = 0.8f)

        assertEquals(
            WidgetBackdrop.Solid(dynamic.surface.copy(alpha = 0.8f)),
            widgetBackdrop(config.appearance, SaberPalette, dynamic),
        )
        assertEquals(dynamic.onSurface, widgetColors(config.appearance, SaberPalette, dynamic).text)
        assertEquals(
            widgetBackdrop(config.copy(background = WidgetBackground.Dark).appearance, SaberPalette, null),
            widgetBackdrop(config.appearance, SaberPalette, null),
        )
        assertEquals(SaberPalette.colorScheme.onSurface, widgetColors(config.appearance, SaberPalette, null).text)
    }

    @Test
    fun `accents come from the palette`() {
        val colors = widgetColors(WidgetConfig().appearance, DuskPalette, null)

        assertEquals(DuskPalette.colorScheme.primary, colors.accent)
        assertEquals(DuskPalette.colorScheme.error, colors.down)
    }

    @Test
    fun `corners follow the button shape, angular shapes are nearly square`() {
        assertTrue(widgetCornerDp(ButtonShapeChoice.Pill) > widgetCornerDp(ButtonShapeChoice.Rounded))
        assertTrue(widgetCornerDp(ButtonShapeChoice.Rounded) > widgetCornerDp(ButtonShapeChoice.Skewed))
        assertEquals(widgetCornerDp(ButtonShapeChoice.Skewed), widgetCornerDp(ButtonShapeChoice.Chamfer))
    }

    @Test
    fun `the corner never exceeds a quarter of the smaller side`() {
        assertEquals(14, cappedCornerDp(28, DpSize(58.dp, 78.dp)))
        assertEquals(28, cappedCornerDp(28, DpSize(270.dp, 180.dp)))
        assertEquals(6, cappedCornerDp(6, DpSize(58.dp, 78.dp)))
        assertEquals(22, cappedCornerDp(28, DpSize(150.dp, 90.dp)))
    }

    @Test
    fun `compare and profile configs with the same colours share one appearance`() {
        val profile = WidgetConfig(
            background = WidgetBackground.Transparent,
            backgroundOpacity = 0.5f,
            transparentText = WidgetTransparentText.Dark,
        )
        val compare = CompareWidgetConfig(
            background = WidgetBackground.Transparent,
            backgroundOpacity = 0.5f,
            transparentText = WidgetTransparentText.Dark,
        )

        assertEquals(profile.appearance, compare.appearance)
    }

    @Test
    fun `the tap target falls back from score to profile to the app`() {
        val score = WidgetLastScore(9, "S", null, "9%", null)
        val withScore = WidgetState.Profile("A", "1", "#1", null, null, lastScore = score)
        val without = withScore.copy(lastScore = null)
        fun config(action: WidgetTapAction) = WidgetConfig(tapAction = action)

        assertEquals(TapTarget.App, tapTarget(WidgetConfig(), "1", withScore))
        assertEquals(TapTarget.Profile("1"), tapTarget(config(WidgetTapAction.OpenProfile), "1", withScore))
        assertEquals(TapTarget.Score(9), tapTarget(config(WidgetTapAction.OpenLastScore), "1", withScore))
        assertEquals(TapTarget.Profile("1"), tapTarget(config(WidgetTapAction.OpenLastScore), "1", without))
        assertEquals(TapTarget.App, tapTarget(config(WidgetTapAction.OpenProfile), null, WidgetState.NoProfile))
    }
}
