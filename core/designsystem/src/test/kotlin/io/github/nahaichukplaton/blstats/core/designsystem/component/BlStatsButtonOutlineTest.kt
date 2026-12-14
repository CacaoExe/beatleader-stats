package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlStatsButtonOutlineTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var density = 1f

    /** Цвет пикселя внутри кнопки, в боковом поле слева от текста, по середине высоты. */
    private fun insideColor(style: BlStatsButtonStyle): Color {
        composeRule.setContent {
            density = LocalDensity.current.density
            BlStatsTheme(palette = SaberPalette, shapes = RoundedShapes) {
                Box(Modifier.background(Background).padding(8.dp)) {
                    BlStatsButton(
                        text = "Compare stats",
                        onClick = {},
                        style = style,
                        modifier = Modifier.testTag(Tag),
                    )
                }
            }
        }
        val pixels = composeRule.onNodeWithTag(Tag).captureToImage().toPixelMap()
        // minimumInteractiveComponentSize добавляет поле только по высоте, если кнопка уже ≥ 48 dp по ширине.
        val x = (InsideOffset.value * density).toInt()
        return pixels[x, pixels.height / 2]
    }

    private fun Color.closeTo(other: Color): Boolean =
        abs(red - other.red) < Tolerance && abs(green - other.green) < Tolerance && abs(blue - other.blue) < Tolerance

    @Test
    fun `outline button has no fill inside`() {
        val inside = insideColor(BlStatsButtonStyle.Outline)

        assertTrue("inside $inside, background $Background", inside.closeTo(Background))
    }

    @Test
    fun `secondary button keeps its dark fill`() {
        val inside = insideColor(BlStatsButtonStyle.Secondary)

        assertTrue("inside $inside, background $Background", !inside.closeTo(Background))
    }

    private companion object {
        const val Tag = "button"
        const val Tolerance = 0.02f
        val Background = Color(0xFF6A3FB5)
        val InsideOffset = 8.dp
    }
}
