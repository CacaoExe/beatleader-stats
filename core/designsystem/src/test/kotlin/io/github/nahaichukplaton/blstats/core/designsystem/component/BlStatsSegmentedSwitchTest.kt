package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.cancel
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.center
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class BlStatsSegmentedSwitchTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setSwitch(
        options: List<String>,
        selected: String,
        onSelect: (String) -> Unit = {},
    ) {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                Switch(options, selected, onSelect)
            }
        }
    }

    @Composable
    private fun Switch(options: List<String>, selected: String, onSelect: (String) -> Unit) {
        BlStatsSegmentedSwitch(options = options, selected = selected, label = { it }, onSelect = onSelect)
    }

    @Test
    fun defaultSwitchIsNarrowerThanParent() {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                Box(modifier = Modifier.width(400.dp).testTag("parent")) {
                    Switch(listOf("Rank", "PP"), "Rank") {}
                }
            }
        }

        val parent = composeRule.onNodeWithTag("parent").getBoundsInRoot()
        val rank = composeRule.onNodeWithText("Rank").getBoundsInRoot()
        val pp = composeRule.onNodeWithText("PP").getBoundsInRoot()
        val total = (pp.right - rank.left).value
        assertTrue("total=$total", total < (parent.right - parent.left).value - 100f)
    }

    @Test
    fun threeOptionSegmentsHaveEqualWidth() {
        val options = listOf("A", "Longer label", "C")
        setSwitch(options, "A")

        val widths = options.map {
            composeRule.onNodeWithText(it).getBoundsInRoot().let { b -> (b.right - b.left).value }
        }
        assertTrue("widths=$widths", widths.all { abs(it - widths[0]) <= 1f })
    }

    @Test
    fun clickingAnotherSegmentCallsOnSelect() {
        val calls = mutableListOf<String>()
        setSwitch(listOf("Rank", "PP"), "Rank") { calls += it }

        composeRule.onNodeWithText("PP").performClick()

        assertEquals(listOf("PP"), calls)
    }

    @Test
    fun clickingSelectedSegmentDoesNotCallOnSelect() {
        val calls = mutableListOf<String>()
        setSwitch(listOf("Rank", "PP"), "Rank") { calls += it }

        composeRule.onNodeWithText("Rank").performClick()

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun onlySelectedSegmentIsMarkedSelected() {
        setSwitch(listOf("Rank", "PP"), "Rank")

        composeRule.onNodeWithText("Rank").assertIsSelected()
        composeRule.onNodeWithText("PP").assertIsNotSelected()
    }

    @Test
    fun selectionSemanticsChangeImmediatelyWithoutWaitingForAnimation() {
        val calls = mutableListOf<String>()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                var selected by remember { mutableStateOf("Rank") }
                Switch(listOf("Rank", "PP"), selected) {
                    calls += it
                    selected = it
                }
            }
        }

        composeRule.onNodeWithText("PP").performClick()
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()

        assertEquals(listOf("PP"), calls)
        composeRule.onNodeWithText("PP").assertIsSelected()
        composeRule.onNodeWithText("Rank").assertIsNotSelected()

        composeRule.onNodeWithText("PP").performClick()
        assertEquals(listOf("PP"), calls)
    }

    private fun filling(value: Boolean) = SemanticsMatcher.expectValue(SegmentFillingKey, value)

    @Test
    fun pressingUnselectedSegmentStartsFillWithoutSelecting() {
        val calls = mutableListOf<String>()
        composeRule.mainClock.autoAdvance = false
        setSwitch(listOf("Rank", "PP"), "Rank") { calls += it }

        composeRule.onNodeWithText("PP").assert(filling(false))
        composeRule.onNodeWithText("PP").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("PP").assert(filling(true)).assertIsNotSelected()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun cancelledPressRollsFillBackAndDoesNotSelect() {
        val calls = mutableListOf<String>()
        composeRule.mainClock.autoAdvance = false
        setSwitch(listOf("Rank", "PP"), "Rank") { calls += it }

        composeRule.onNodeWithText("PP").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("PP").performTouchInput { cancel() }
        composeRule.mainClock.advanceTimeBy(100)

        composeRule.onNodeWithText("PP").assert(filling(false)).assertIsNotSelected()
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun releaseSelectsOnceAndKeepsFill() {
        val calls = mutableListOf<String>()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                var selected by remember { mutableStateOf("Rank") }
                Switch(listOf("Rank", "PP"), selected) {
                    calls += it
                    selected = it
                }
            }
        }

        composeRule.onNodeWithText("PP").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("PP").performTouchInput { up() }
        repeat(10) {
            composeRule.mainClock.advanceTimeBy(16)
            composeRule.onNodeWithText("PP").assert(filling(true))
        }
        composeRule.mainClock.advanceTimeBy(1000)

        assertEquals(listOf("PP"), calls)
        composeRule.onNodeWithText("PP").assertIsSelected().assert(filling(true))
        composeRule.onNodeWithText("Rank").assert(filling(false))
    }

    @Test
    fun pressingSelectedSegmentDoesNothing() {
        val calls = mutableListOf<String>()
        composeRule.mainClock.autoAdvance = false
        setSwitch(listOf("Rank", "PP"), "Rank") { calls += it }

        composeRule.onNodeWithText("Rank").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("Rank").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(1000)

        composeRule.onNodeWithText("Rank").assertIsSelected().assert(filling(true))
        composeRule.onNodeWithText("PP").assert(filling(false))
        assertEquals(emptyList<String>(), calls)
    }

    /** Цвет пикселя выбранного сегмента [selected] на доле [xFraction] его ширины, посередине по высоте. */
    private fun fillAt(
        options: List<String>,
        selected: String,
        xFraction: Float,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ): Color {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                BlStatsTheme(palette = SaberPalette, shapes = RoundedShapes) {
                    BlStatsSegmentedSwitch(
                        options = options,
                        selected = selected,
                        label = { it },
                        onSelect = {},
                        modifier = Modifier.width(300.dp),
                    )
                }
            }
        }
        val pixels = composeRule.onNodeWithText(selected).captureToImage().toPixelMap()
        return pixels[(pixels.width * xFraction).toInt(), pixels.height / 2]
    }

    private fun Color.distanceTo(other: Color) =
        abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue)

    private fun assertFlowsStartToEnd(color: Color) {
        val start = SaberPalette.buttonFillStart
        val end = SaberPalette.buttonFillEnd
        assertTrue("$color should be nearer $start than $end", color.distanceTo(start) < color.distanceTo(end))
    }

    private fun assertFlowsEndToStart(color: Color) {
        val start = SaberPalette.buttonFillStart
        val end = SaberPalette.buttonFillEnd
        assertTrue("$color should be nearer $end than $start", color.distanceTo(end) < color.distanceTo(start))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun firstSegmentFillFlowsStartToEnd() {
        assertFlowsStartToEnd(fillAt(listOf("A", "B"), "A", 0.15f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun lastSegmentFillFlowsEndToStart() {
        assertFlowsEndToStart(fillAt(listOf("A", "B"), "B", 0.15f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun lastSegmentFillEndsOnStartColor() {
        assertFlowsStartToEnd(fillAt(listOf("A", "B"), "B", 0.85f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun middleSegmentOfThreeFlowsLikeTheFirst() {
        assertFlowsStartToEnd(fillAt(listOf("A", "B", "C"), "B", 0.15f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun lastSegmentOfThreeFlowsEndToStart() {
        assertFlowsEndToStart(fillAt(listOf("A", "B", "C"), "C", 0.15f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun singleSegmentFillIsUnchanged() {
        assertFlowsStartToEnd(fillAt(listOf("A"), "A", 0.15f))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun rightmostSegmentInRtlFlowsEndToStart() {
        // В RTL первый вариант лежит справа: реверс у крайнего справа сегмента, у левого заливка прежняя.
        assertFlowsEndToStart(fillAt(listOf("A", "B"), "A", 0.15f, LayoutDirection.Rtl))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun leftmostSegmentInRtlKeepsTheOldFill() {
        assertFlowsStartToEnd(fillAt(listOf("A", "B"), "B", 0.15f, LayoutDirection.Rtl))
    }

    @Test
    fun longLabelsStayClickable() {
        val long = "Подписки и подписчики и ещё много слов"
        val calls = mutableListOf<String>()
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                BlStatsTheme(palette = SaberPalette) {
                    Switch(listOf("Rank", long), "Rank") { calls += it }
                }
            }
        }

        composeRule.onNodeWithText(long).performClick()

        assertEquals(listOf(long), calls)
    }

    @Test
    fun segmentsHaveEqualHeightWhenOneLabelWraps() {
        val long = "Подписки и подписчики и ещё много слов"
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                BlStatsTheme(palette = SaberPalette) {
                    Switch(listOf("PP", long), "PP") {}
                }
            }
        }

        val shortHeight = composeRule.onNodeWithText("PP").getBoundsInRoot().let { (it.bottom - it.top).value }
        val wrappedHeight = composeRule.onNodeWithText(long).getBoundsInRoot().let { (it.bottom - it.top).value }

        val diff = abs(shortHeight - wrappedHeight)
        assertTrue("short=$shortHeight wrapped=$wrappedHeight", diff <= 1f)
        assertTrue(shortHeight >= 48f)
    }
}
