package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllPalettes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

private const val Tag = "map"

/** Настоящие пиксели холста: цвет точек, ничьи и границы экрана. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class CaptureMapRenderTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun render(map: GlobalMap, background: Color = Color.Black): Pair<GlobalMapLayout, PixelMap> {
        val layout = layOutGlobalMap(map)
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.background(background)) {
                    CaptureMap(layout, rememberMapCamera(), {}, Modifier.size(300.dp).testTag(Tag))
                }
            }
        }
        return layout to composeRule.onNodeWithTag(Tag).captureToImage().toPixelMap()
    }

    /** Цвет в точке карты [leaderboardId], сдвинутой вправо на [offset] её радиуса. */
    private fun PixelMap.colorAt(layout: GlobalMapLayout, leaderboardId: String, offset: Float = 0f): Color {
        val viewport = composeRule.density.mapViewport(width.toFloat(), height.toFloat(), layout)
        val camera = viewport.clamp(MapCamera())
        val batch = layout.territories.flatMap { it.dots }.first { leaderboardId in it.leaderboardIds }
        val i = batch.leaderboardIds.indexOf(leaderboardId)
        val x = viewport.screenX(camera, batch.xy[2 * i] + batch.size.radius * offset)
        val y = viewport.screenY(camera, batch.xy[2 * i + 1])
        return this[x.roundToInt(), y.roundToInt()]
    }

    @Test
    fun `dot has the color of the clan and dark colors are lightened`() {
        val (layout, pixels) = render(
            GlobalMap(
                points = listOf(
                    SampleGlobalMap.point("luck", SampleGlobalMap.luck.id),
                    SampleGlobalMap.point("catt", SampleGlobalMap.catt.id),
                ),
                clans = listOf(SampleGlobalMap.luck, SampleGlobalMap.catt),
            ),
        )

        assertEquals(parseHexColor("#47ffaf"), pixels.colorAt(layout, "luck"))
        val catt = pixels.colorAt(layout, "catt")
        assertTrue("$catt is too dark", catt.luminance() >= 0.14f)
        assertTrue("$catt is not blue", catt.blue > catt.red)
    }

    @Test
    fun `tie is a white ring around the clan color`() {
        val (layout, pixels) = render(
            GlobalMap(
                points = listOf(SampleGlobalMap.point("tie", SampleGlobalMap.luck.id, isTie = true)),
                clans = listOf(SampleGlobalMap.luck),
            ),
        )

        assertEquals(parseHexColor("#47ffaf"), pixels.colorAt(layout, "tie"))
        assertEquals(Color.White, pixels.colorAt(layout, "tie", offset = 0.8f))
        assertEquals(Color.Black, pixels.colorAt(layout, "tie", offset = 1.2f))
    }

    @Test
    fun `tag has a black outline over the dots`() {
        val (_, pixels) = render(
            GlobalMap(
                points = List(300) { SampleGlobalMap.point("$it", SampleGlobalMap.luck.id, stars = 14.0) },
                clans = listOf(SampleGlobalMap.luck.copy(color = "#fff700")),
            ),
            background = Color.Green,
        )

        // Фон зелёный, точки жёлтые: чёрным может быть только контур букв.
        val black = (0 until pixels.height).sumOf { y ->
            (0 until pixels.width).count { x -> pixels[x, y].luminance() < 0.002f }
        }
        assertTrue("only $black black pixels", black > 300)
    }

    @Test
    fun `dots are visible on the background of every theme`() {
        var palette by mutableStateOf(SaberPalette)
        composeRule.setContent {
            BlStatsTheme(palette = palette) { BlStatsBackground(Modifier.testTag(Tag)) {} }
        }
        val dark = listOf("#000000", "#0400ff", "#7400d4", "#165d31", "#585555", "#e40000", "#da1b1b", "#2180de")
        AllPalettes.forEach {
            palette = it
            composeRule.waitForIdle()
            val pixels = composeRule.onNodeWithTag(Tag).captureToImage().toPixelMap()
            val brightest = (0 until pixels.height step 4).maxOf { y ->
                (0 until pixels.width step 4).maxOf { x -> pixels[x, y].luminance() }
            }
            dark.forEach { hex ->
                val dot = visibleOnDark(checkNotNull(parseHexColor(hex)))
                val contrast = (dot.luminance() + 0.05f) / (brightest + 0.05f)
                assertTrue("$hex on ${it.background}: $contrast", contrast >= 3f)
            }
        }
    }
}
