package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ChamferShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h800dp-xxhdpi")
class BlStatsNeonPlateTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val palette = SaberPalette

    /** Плитки всех форм на чёрной подложке с полем [Margin]; на каждую по снимку подложки. */
    private fun capture(): List<PixelMap> {
        composeRule.setContent {
            Column {
                AllShapes.indices.chunked(2).forEach { row ->
                    Row {
                        row.forEach { index ->
                            Box(Modifier.testTag("backdrop$index").background(Color.Black).padding(Margin)) {
                                Box(
                                    Modifier
                                        .size(TileWidth, TileHeight)
                                        .blStatsNeonPlate(palette, AllShapes[index].tileShape),
                                )
                            }
                        }
                    }
                }
            }
        }
        return AllShapes.indices.map { composeRule.onNodeWithTag("backdrop$it").captureToImage().toPixelMap() }
    }

    /** Пиксель в точке [x], [y] dp от левого верхнего угла плитки. */
    private fun PixelMap.at(x: Float, y: Float): Color {
        val density = composeRule.density.density
        return this[((Margin.value + x) * density).toInt(), ((Margin.value + y) * density).toInt()]
    }

    private fun assertClose(message: String, expected: Color, actual: Color, tolerance: Float) {
        val diff = maxOf(
            abs(expected.red - actual.red),
            abs(expected.green - actual.green),
            abs(expected.blue - actual.blue),
        )
        assertTrue("$message: expected $expected, got $actual", diff <= tolerance)
    }

    private fun assertEdge(pixels: PixelMap, shape: Int, accent: Color, x: (Float) -> Float) {
        val middle = TileHeight.value / 2
        val neon = pixels.at(x(NeonDepth), middle)
        assertClose("shape $shape: neon line", accent, neon, NeonTolerance)
        listOf(OuterRimDepth, InnerRimDepth).forEach { depth ->
            val rim = pixels.at(x(depth), middle)
            assertTrue(
                "shape $shape: rim at $depth dp is not darker than the neon: $rim vs $neon",
                rim.luminance() < neon.luminance() * DarkerRatio,
            )
            assertTrue("shape $shape: no rim at $depth dp: $rim", rim.luminance() > MinRimLuminance)
        }
        val inside = x(PastFrame)
        val fill = lerp(palette.buttonFillStart, palette.buttonFillEnd, inside / TileWidth.value)
        val expected = Color(fill.red * PlateFillAlpha, fill.green * PlateFillAlpha, fill.blue * PlateFillAlpha)
        assertClose("shape $shape: only the fill past the frame", expected, pixels.at(inside, middle), FillTolerance)
    }

    @Test
    fun `neon line runs between two dark rims on the left and right edges`() {
        capture().forEachIndexed { index, pixels ->
            assertEdge(pixels, index, palette.accentStart) { it }
            assertEdge(pixels, index, palette.accentEnd) { TileWidth.value - it }
        }
    }

    @Test
    fun `frame follows the corners of every shape`() {
        val captured = capture()
        // Радиус скругления плитки (у Chamfer — размер среза), см. BlStatsShapes.
        val corners = mapOf(SkewedShapes to 6f, RoundedShapes to 20f, PillShapes to 28f, ChamferShapes to 14f)
        corners.forEach { (shapes, corner) ->
            val pixels = captured[AllShapes.indexOf(shapes)]
            // Точка на 2,4 dp внутрь по нормали от середины угла.
            val point = if (shapes == ChamferShapes) {
                corner / 2 + NeonDepth / sqrt(2f)
            } else {
                corner - (corner - NeonDepth) / sqrt(2f)
            }
            val neon = lerp(palette.accentStart, palette.accentEnd, point / TileWidth.value)
            assertClose("corner $corner: neon line", neon, pixels.at(point, point), NeonTolerance)

            val outside = pixels.at(1f, 1f)
            // У почти прямого угла Skewed точка попадает в свечение, у остальных форм она дальше него.
            if (shapes == SkewedShapes) {
                assertTrue("corner $corner: rim outside the shape: $outside", outside.luminance() < MinRimLuminance)
            } else {
                assertEquals("corner $corner: outside the glow", Color.Black, outside)
            }
        }
    }

    private companion object {
        val Margin = 10.dp
        val TileWidth = 174.dp
        val TileHeight = 150.dp
        const val OuterRimDepth = 1f
        const val NeonDepth = 2.4f
        const val InnerRimDepth = 4f
        const val PastFrame = 10f
        const val NeonTolerance = 0.17f
        const val FillTolerance = 0.03f
        const val DarkerRatio = 0.6f
        const val MinRimLuminance = 0.02f
    }
}
