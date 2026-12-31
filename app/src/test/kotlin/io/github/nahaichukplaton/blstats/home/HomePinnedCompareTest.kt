package io.github.nahaichukplaton.blstats.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.assertNotCut
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllPalettes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Плитка сравнения закреплена внизу «Главной», остальные плитки прокручиваются отдельно от неё. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h1000dp")
class HomePinnedCompareTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clicks = mutableListOf<String>()
    private var screenHeight by mutableStateOf(500.dp)
    private var palette by mutableStateOf(AllPalettes.first())
    private var shapes by mutableStateOf(AllShapes.first())

    private fun item(title: String, wide: Boolean = false, subtitle: String? = null) =
        HomeTileItem(title, R.drawable.ic_home_leaderboard, subtitle, { clicks += title }, wide)

    /** Сетка из [count] плиток «T1», «T2»… и закреплённой «Compare» на чёрном фоне. */
    private fun showGrid(count: Int, height: Dp, fontScale: Float = 1f, subtitle: String? = null) {
        screenHeight = height
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(palette, shapes) {
                    Box(Modifier.height(screenHeight).background(Color.Black).testTag("screen")) {
                        HomeTileGrid(
                            tiles = (1..count).map { item("T$it") },
                            modifier = Modifier.fillMaxSize(),
                            pinned = item("Compare", wide = true, subtitle = subtitle),
                        )
                    }
                }
            }
        }
    }

    private fun tile(title: String): SemanticsNodeInteraction = composeRule.onNode(hasClickAction() and hasText(title))

    private fun bounds(title: String): DpRect = tile(title).getBoundsInRoot()

    /** Границы без обрезки прокруткой. */
    private fun top(title: String): Float = tile(title).fetchSemanticsNode().positionInRoot.y

    private fun scrollToEnd() = repeat(3) {
        composeRule.onNodeWithTag("screen").performTouchInput {
            down(Offset(centerX, height * SwipeStart))
            moveTo(Offset(centerX, 0f))
            up()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `compare stands at the bottom of the home screen`() {
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(), {}) } }

        val compare = bounds("Compare")

        assertEquals(136f, compare.height.value, 0.5f)
        assertEquals(1000f - 16f, compare.bottom.value, 0.5f)
        assertEquals(393f - 32f, compare.width.value, 0.5f)
        assertEquals(150f, bounds("Clans").height.value, 0.5f)
    }

    @Test
    @Config(qualifiers = "w393dp-h560dp")
    fun `the card and the tiles scroll while compare stays`() {
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(showFindProfile = true), {}) } }
        val compare = bounds("Compare")
        val clans = top("Clans")
        val card = composeRule.onNodeWithText("Find a player").fetchSemanticsNode().positionInRoot.y

        tile("Clans").performTouchInput { swipeUp() }

        assertEquals(compare, bounds("Compare"))
        val moved = clans - top("Clans")
        assertTrue("tiles did not move", moved > 50f)
        val cardNow = composeRule.onNodeWithText("Find a player").fetchSemanticsNode().positionInRoot.y
        assertEquals(moved, card - cardNow, 1f)
    }

    @Test
    fun `the last tile scrolls out completely and can be tapped`() {
        showGrid(count = 7, height = 500.dp)

        scrollToEnd()

        val last = bounds("T7")
        assertEquals("last tile is cut", 150f, last.height.value, 0.5f)
        assertEquals("gap above compare", 12f, (bounds("Compare").top - last.bottom).value, 0.5f)
        tile("T7").performClick()
        assertEquals(listOf("T7"), clicks)
    }

    @Test
    fun `a drag that starts on compare scrolls the tiles`() {
        showGrid(count = 7, height = 500.dp)
        val before = top("T1")

        tile("Compare").performTouchInput {
            down(center)
            moveBy(Offset(0f, -200f))
            up()
        }
        composeRule.waitForIdle()

        assertTrue("tiles did not move", top("T1") < before - 100f)
        assertEquals(emptyList<String>(), clicks)
    }

    @Test
    fun `taps around compare never reach a tile`() {
        showGrid(count = 7, height = 500.dp)
        val area = bounds("Compare")
        val density = composeRule.density.density
        val points = listOf(
            area.left + 1.dp to area.top + 1.dp,
            area.right - 1.dp to area.top + 1.dp,
            area.left + 1.dp to area.bottom - 1.dp,
            area.left + 60.dp to area.top + 30.dp,
            area.left + 60.dp to area.bottom + 8.dp,
            area.left - 8.dp to area.top + 40.dp,
        )

        points.forEach { (x, y) ->
            composeRule.onNodeWithTag("screen").performTouchInput { click(Offset(x.value, y.value) * density) }
        }

        assertEquals(emptySet<String>(), clicks.toSet() - "Compare")
        assertTrue("compare did not get its tap", "Compare" in clicks)
    }

    @Test
    fun `the fifth tile keeps its size and leaves the place on the right empty`() {
        showGrid(count = 5, height = 1000.dp)

        val first = bounds("T1")
        val fifth = bounds("T5")

        assertEquals(first.width.value, fifth.width.value, 0.5f)
        assertEquals(first.height.value, fifth.height.value, 0.5f)
        assertEquals(first.left.value, fifth.left.value, 0.5f)
        assertTrue("fifth tile is not in its own row", fifth.top >= bounds("T4").bottom)
    }

    @Test
    fun `compare is pinned only while it takes at most a third of the height`() {
        showGrid(count = 4, height = 408.dp)
        assertEquals(408f - 16f, bounds("Compare").bottom.value, 0.5f)

        composeRule.runOnIdle { screenHeight = 405.dp }
        composeRule.waitForIdle()

        val density = composeRule.density.density
        assertEquals("compare is not after the last row", top("T4") + (150f + 12f) * density, top("Compare"), 1f)
        scrollToEnd()
        assertEquals(405f - 16f, bounds("Compare").bottom.value, 0.5f)
        assertEquals(136f, bounds("Compare").height.value, 0.5f)
        tile("Compare").performClick()
        assertEquals(listOf("Compare"), clicks)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `compare that grew with the font counts with its real height`() {
        showGrid(count = 4, height = 420.dp, fontScale = 3f, subtitle = "Alice vs Bob")

        assertTrue("compare is still pinned", top("Compare") > top("T4"))
        composeRule.runOnIdle { screenHeight = 1000.dp }
        composeRule.waitForIdle()

        val compare = bounds("Compare")
        assertTrue("compare did not grow: $compare", compare.height > 140.dp)
        assertEquals(1000f - 16f, compare.bottom.value, 0.5f)
    }

    @Test
    fun `talkback reads the tiles first and compare after them`() {
        showGrid(count = 4, height = 500.dp)

        fun groupIndex(title: String): Float {
            val group = generateSequence(tile(title).fetchSemanticsNode()) { it.parent }
                .first { it.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true }
            return group.config.getOrNull(SemanticsProperties.TraversalIndex) ?: 0f
        }

        assertTrue(groupIndex("T4") < groupIndex("Compare"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w393dp-h1000dp-xhdpi")
    fun `tiles fade out towards compare and the glow is not cut`() {
        // Второй ряд начинается на 178 dp и уходит под «Compare» (верх на 288 dp).
        showGrid(count = 6, height = 440.dp)
        val pixels = screenPixels()

        val solid = frameLight(pixels, 220.dp)
        val fading = frameLight(pixels, 264.dp)
        val gone = frameLight(pixels, 281.dp)

        assertTrue("no fade: $solid, $fading, $gone", solid > fading * 1.5f && fading > gone * 1.5f)
        assertTrue("glow is cut", pixels[px(14.dp), px(90.dp)] != Color.Black)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w393dp-h1000dp-xhdpi")
    fun `tiles do not fade when there is nothing left to scroll`() {
        // Плитки помещаются ровно: последний ряд стоит в 12 dp над «Compare».
        showGrid(count = 4, height = 492.dp)
        val fitting = screenPixels()
        assertSamePixels(fitting, fromTop = 178.dp, toTop = 16.dp)

        composeRule.runOnIdle { screenHeight = 440.dp }
        composeRule.waitForIdle()
        scrollToEnd()

        // У нижнего края прокрутки ряд выглядит так же, как без неё.
        val scrolled = screenPixels()
        val shift = px(52.dp)
        for (y in px(180.dp)..px(326.dp) step 7) {
            for (x in 0 until scrolled.width step 5) {
                assertClose(fitting[x, y], scrolled[x, y - shift], "at $x, $y")
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h640dp")
    fun `compare is readable in every theme and shape on a narrow screen with a large font`() {
        showGrid(count = 5, height = 640.dp, fontScale = 2f, subtitle = "Al vs Bo")

        AllPalettes.forEach { nextPalette ->
            AllShapes.forEach { nextShapes ->
                composeRule.runOnIdle {
                    palette = nextPalette
                    shapes = nextShapes
                }
                composeRule.assertNotCut("Compare")
                composeRule.assertNotCut("Al vs Bo")
                assertEquals(640f - 16f, bounds("Compare").bottom.value, 0.5f)
                tile("T1").assertIsDisplayed()
            }
        }
    }

    private fun px(value: Dp): Int = (value.value * composeRule.density.density).toInt()

    private fun screenPixels(): PixelMap = composeRule.onNodeWithTag("screen").captureToImage().toPixelMap()

    /** Самая яркая точка левой рамки первой колонки на высоте [y]. */
    private fun frameLight(pixels: PixelMap, y: Dp): Float =
        (px(16.dp)..px(22.dp)).maxOf { pixels[it, px(y)].luminance() }

    /** Ряды, начинающиеся на [fromTop] и [toTop], нарисованы одинаково (кроме надписей в середине). */
    private fun assertSamePixels(pixels: PixelMap, fromTop: Dp, toTop: Dp) {
        for (y in 0..px(148.dp) step 7) {
            for (x in 0..px(24.dp)) {
                assertClose(pixels[x, px(toTop) + y], pixels[x, px(fromTop) + y], "at $x, $y")
            }
        }
    }

    private fun assertClose(expected: Color, actual: Color, where: String) {
        val difference = maxOf(
            abs(expected.red - actual.red),
            abs(expected.green - actual.green),
            abs(expected.blue - actual.blue),
        )
        assertTrue("$where: $expected != $actual", difference <= 0.02f)
    }

    private companion object {
        /** Выше закреплённой плитки: свайп идёт по самому списку. */
        const val SwipeStart = 0.55f
    }
}
