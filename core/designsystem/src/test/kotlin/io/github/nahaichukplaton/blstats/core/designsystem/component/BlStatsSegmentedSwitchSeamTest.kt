package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.cancel
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ChamferShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SakuraPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Стык сегментов не должен быть виден: ни рамки, ни тёмной полосы, ни просвета. Подписи пустые, чтобы буквы не
 * давали пиков; пиком считается пиксель, который выходит за диапазон цветов пикселей на 8 px левее и правее него.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlStatsSegmentedSwitchSeamTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(shapes: BlStatsShapes, options: List<String>, selected: String) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SakuraPalette, shapes = shapes) {
                Box(modifier = Modifier.background(Backdrop).testTag(Tag)) {
                    var current by remember { mutableStateOf(selected) }
                    BlStatsSegmentedSwitch(
                        options = options,
                        selected = current,
                        label = { "" },
                        onSelect = { current = it },
                        modifier = Modifier.width(SwitchWidth),
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(FrameMillis)
    }

    private fun press(fraction: Float) = composeRule.onNodeWithTag(Tag).performTouchInput {
        down(Offset(width * fraction, height / 2f))
    }

    private fun assertNoSeam() {
        val pixels = composeRule.onNodeWithTag(Tag).captureToImage().toPixelMap()
        val artifacts = findArtifacts(pixels)
        assertTrue("seam artifacts (x,y): ${artifacts.take(MaxReported)} of ${artifacts.size}", artifacts.isEmpty())
    }

    private fun findArtifacts(pixels: PixelMap): List<Pair<Int, Int>> {
        val found = mutableListOf<Pair<Int, Int>>()
        for (y in EdgeMargin until pixels.height - EdgeMargin) {
            for (x in EndMargin until pixels.width - EndMargin) {
                val p = pixels[x, y]
                val a = pixels[x - Window, y]
                val b = pixels[x + Window, y]
                if (p.sticksOut(a, b)) found += x to y
            }
        }
        return found
    }

    private fun Color.sticksOut(a: Color, b: Color): Boolean =
        outside(red, a.red, b.red) || outside(green, a.green, b.green) || outside(blue, a.blue, b.blue)

    private fun outside(value: Float, a: Float, b: Float) =
        value > maxOf(a, b) + Tolerance || value < minOf(a, b) - Tolerance

    /** Рамка невыбранного сегмента на стыке не рисуется (на ступени заливка/затемнение её не ловит поиск пиков). */
    private fun assertNoBorderInside() {
        val pixels = composeRule.onNodeWithTag(Tag).captureToImage().toPixelMap()
        val border = Color(BorderArgb)
        val onBorder = mutableListOf<Pair<Int, Int>>()
        for (y in EdgeMargin until pixels.height - EdgeMargin) {
            for (x in EndMargin until pixels.width - EndMargin) {
                val p = pixels[x, y]
                if (p.isCloseTo(border)) onBorder += x to y
            }
        }
        assertTrue("border-coloured (x,y): ${onBorder.take(MaxReported)} of ${onBorder.size}", onBorder.isEmpty())
    }

    private fun Color.isCloseTo(other: Color) =
        abs(red - other.red) < BorderTolerance && abs(green - other.green) < BorderTolerance &&
            abs(blue - other.blue) < BorderTolerance

    private fun rest(shapes: BlStatsShapes, options: List<String>, selected: String) {
        show(shapes, options, selected)
        assertNoSeam()
        assertNoBorderInside()
    }

    private fun pressedMidway(shapes: BlStatsShapes, options: List<String>, selected: String) {
        show(shapes, options, selected)
        press(LastSegmentX)
        composeRule.mainClock.advanceTimeBy(HalfFillMillis)
        assertNoSeam()
    }

    private fun cancelledMidway(shapes: BlStatsShapes) {
        show(shapes, Two, "A")
        press(LastSegmentX)
        composeRule.mainClock.advanceTimeBy(FullFillMillis)
        composeRule.onNodeWithTag(Tag).performTouchInput { cancel() }
        composeRule.mainClock.advanceTimeBy(HalfFillMillis)
        assertNoSeam()
    }

    private fun selectingMidway(shapes: BlStatsShapes) {
        show(shapes, Two, "A")
        press(LastSegmentX)
        composeRule.mainClock.advanceTimeBy(HalfFillMillis)
        composeRule.onNodeWithTag(Tag).performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(HalfFillMillis)
        assertNoSeam()
    }

    @Test fun roundedRestLeftSelected() = rest(RoundedShapes, Two, "A")

    @Test fun roundedRestRightSelected() = rest(RoundedShapes, Two, "B")

    @Test fun roundedPressedMidway() = pressedMidway(RoundedShapes, Two, "A")

    @Test fun roundedCancelledMidway() = cancelledMidway(RoundedShapes)

    @Test fun roundedSelectingMidway() = selectingMidway(RoundedShapes)

    @Test fun roundedThreeRestMiddleSelected() = rest(RoundedShapes, Three, "B")

    @Test fun roundedThreeRestLeftSelected() = rest(RoundedShapes, Three, "A")

    @Test fun roundedThreePressedMidway() = pressedMidway(RoundedShapes, Three, "A")

    @Test fun skewedRestLeftSelected() = rest(SkewedShapes, Two, "A")

    @Test fun skewedRestRightSelected() = rest(SkewedShapes, Two, "B")

    @Test fun skewedPressedMidway() = pressedMidway(SkewedShapes, Two, "A")

    @Test fun skewedCancelledMidway() = cancelledMidway(SkewedShapes)

    @Test fun skewedSelectingMidway() = selectingMidway(SkewedShapes)

    @Test fun skewedThreeRestMiddleSelected() = rest(SkewedShapes, Three, "B")

    @Test fun skewedThreeRestLeftSelected() = rest(SkewedShapes, Three, "A")

    @Test fun skewedThreePressedMidway() = pressedMidway(SkewedShapes, Three, "A")

    @Test fun pillRestLeftSelected() = rest(PillShapes, Two, "A")

    @Test fun pillPressedMidway() = pressedMidway(PillShapes, Two, "A")

    @Test fun pillThreeRestLeftSelected() = rest(PillShapes, Three, "A")

    @Test fun chamferRestLeftSelected() = rest(ChamferShapes, Two, "A")

    @Test fun chamferPressedMidway() = pressedMidway(ChamferShapes, Two, "A")

    @Test fun chamferThreeRestLeftSelected() = rest(ChamferShapes, Three, "A")

    private companion object {
        val Two = listOf("A", "B")
        val Three = listOf("A", "B", "C")
        val SwitchWidth = 300.dp
        val Backdrop = Color(0xFF101010)
        const val Tag = "seamRoot"
        const val LastSegmentX = 0.85f
        const val FrameMillis = 16L
        const val HalfFillMillis = 225L
        const val FullFillMillis = 450L

        /** Строки у верхнего и нижнего края и столбцы у концов не смотрим: там внешняя рамка и срезы формы. */
        const val EdgeMargin = 6
        const val EndMargin = 30
        const val Window = 8
        const val Tolerance = 0.04f
        const val BorderArgb = 0xFF2A2A33
        const val BorderTolerance = 0.015f
        const val MaxReported = 8
    }
}
