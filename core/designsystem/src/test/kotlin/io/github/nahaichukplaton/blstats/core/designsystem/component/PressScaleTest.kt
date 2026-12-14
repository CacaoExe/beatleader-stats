package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.ReusableContentHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.center
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PressScaleTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun scaleOf(tag: String): Float =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config[PressScaleKey]()

    private fun settle() {
        composeRule.mainClock.advanceTimeBy(SettleMillis)
    }

    // Большой бокс: сдвиг края от сжатия до 0.97 заметно больше пикселя.
    private var clicks = 0
    private val source = MutableInteractionSource()

    private fun showBox() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(
                Modifier
                    .testTag("box")
                    .size(300.dp)
                    .pressScale(source)
                    .clickable(interactionSource = source, indication = null, onClick = { clicks++ }),
            )
        }
    }

    @Test
    fun `scales down while pressed`() {
        showBox()
        composeRule.onNodeWithTag("box").performTouchInput { down(center) }
        settle()

        assertEquals(PressedScale, scaleOf("box"), Tolerance)
    }

    @Test
    fun `returns to one on release`() {
        showBox()
        composeRule.onNodeWithTag("box").performTouchInput { down(center) }
        settle()
        composeRule.onNodeWithTag("box").performTouchInput { up() }
        settle()

        assertEquals(1f, scaleOf("box"), Tolerance)
    }

    @Test
    fun `quick tap still dips below one and returns`() {
        showBox()
        composeRule.onNodeWithTag("box").performTouchInput {
            down(center)
            up()
        }
        var min = scaleOf("box")
        repeat(SettleFrames) {
            composeRule.mainClock.advanceTimeByFrame()
            min = minOf(min, scaleOf("box"))
        }
        settle()

        assertTrue("min=$min", min < DipThreshold)
        assertEquals(1f, scaleOf("box"), Tolerance)
    }

    @Test
    fun `returns to one when the finger moves out`() {
        showBox()
        composeRule.onNodeWithTag("box").performTouchInput {
            down(center)
        }
        settle()
        composeRule.onNodeWithTag("box").performTouchInput {
            moveTo(Offset(-500f, -500f))
        }
        settle()

        // Нажатие отменилось уже при выходе пальца, до up().
        assertEquals(1f, scaleOf("box"), Tolerance)
        composeRule.onNodeWithTag("box").performTouchInput { up() }
    }

    @Test
    fun `hit area keeps its full size while shrunk`() {
        showBox()
        val before = composeRule.onNodeWithTag("box").getBoundsInRoot()
        composeRule.onNodeWithTag("box").performTouchInput { down(center) }
        settle()

        assertEquals(PressedScale, scaleOf("box"), Tolerance)
        assertEquals(before, composeRule.onNodeWithTag("box").getBoundsInRoot())
    }

    @Test
    fun `tap near the edge held past the dip still clicks`() {
        showBox()
        composeRule.onNodeWithTag("box").performTouchInput { down(Offset(2f, centerY)) }
        settle()
        composeRule.onNodeWithTag("box").performTouchInput { up() }
        settle()

        assertEquals(1, clicks)
    }

    @Test
    fun `second press during the return dips again`() {
        showBox()
        val first = PressInteraction.Press(Offset.Zero)
        source.tryEmit(first)
        settle()
        source.tryEmit(PressInteraction.Release(first))
        composeRule.mainClock.advanceTimeBy(ReturnPartMillis)
        val midReturn = scaleOf("box")
        assertTrue("midReturn=$midReturn", midReturn < 1f)
        source.tryEmit(PressInteraction.Press(Offset.Zero))
        settle()

        assertEquals(PressedScale, scaleOf("box"), Tolerance)
    }

    @Test
    fun `stays shrunk until every active press is released`() {
        showBox()
        val first = PressInteraction.Press(Offset.Zero)
        val second = PressInteraction.Press(Offset.Zero)
        source.tryEmit(first)
        source.tryEmit(second)
        settle()
        source.tryEmit(PressInteraction.Release(first))
        settle()
        assertEquals(PressedScale, scaleOf("box"), Tolerance)

        source.tryEmit(PressInteraction.Cancel(second))
        settle()
        assertEquals(1f, scaleOf("box"), Tolerance)
    }

    @Test
    fun `cancelled press returns to one`() {
        showBox()
        composeRule.onNodeWithTag("box").performTouchInput { down(center) }
        settle()
        composeRule.onNodeWithTag("box").performTouchInput { cancel() }
        settle()

        assertEquals(1f, scaleOf("box"), Tolerance)
    }

    @Test
    fun `follows a replaced interaction source`() {
        composeRule.mainClock.autoAdvance = false
        val second = MutableInteractionSource()
        var current by mutableStateOf<MutableInteractionSource>(source)
        composeRule.setContent { Box(Modifier.testTag("box").size(300.dp).pressScale(current)) }
        current = second
        composeRule.mainClock.advanceTimeByFrame()

        source.tryEmit(PressInteraction.Press(Offset.Zero))
        settle()
        assertEquals(1f, scaleOf("box"), Tolerance)

        second.tryEmit(PressInteraction.Press(Offset.Zero))
        settle()
        assertEquals(PressedScale, scaleOf("box"), Tolerance)
    }

    @Test
    fun `deactivated and reused node does not stay shrunk`() {
        var active by mutableStateOf(true)
        composeRule.setContent {
            Box(Modifier.size(400.dp)) {
                ReusableContentHost(active) { Box(Modifier.testTag("box").size(300.dp).pressScale(source)) }
            }
        }
        source.tryEmit(PressInteraction.Press(Offset.Zero))
        composeRule.waitForIdle()
        assertEquals(PressedScale, scaleOf("box"), Tolerance)

        active = false
        composeRule.waitForIdle()
        active = true
        composeRule.waitForIdle()

        assertEquals(1f, scaleOf("box"), Tolerance)
    }

    @Test
    fun `button without opt-in never scales`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                BlStatsButton(text = "Plain", onClick = {}, modifier = Modifier.testTag("button"))
            }
        }
        composeRule.onNodeWithTag("button").performTouchInput { down(center) }
        settle()

        // Масштаб рисуется только в draw, пикселей Robolectric не даёт; проверяем, что модификатор не подключён.
        val config = composeRule.onNodeWithTag("button").fetchSemanticsNode().config
        assertTrue(!config.contains(PressScaleKey))
    }

    @Test
    fun `button with opt-in scales on press`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                BlStatsButton(text = "Scaled", onClick = {}, modifier = Modifier.testTag("button"), pressScale = true)
            }
        }
        composeRule.onNodeWithTag("button").performTouchInput { down(center) }
        settle()

        assertEquals(PressedScale, scaleOf("button"), Tolerance)
    }

    private companion object {
        const val SettleMillis = 1000L
        const val ReturnPartMillis = 30L
        const val SettleFrames = 30
        const val Tolerance = 0.002f
        const val DipThreshold = 0.99f
    }
}

/** Анимации выключены в настройках системы (`MotionDurationScale` = 0): масштаб не меняется. */
@RunWith(RobolectricTestRunner::class)
class PressScaleNoMotionTest {
    @get:Rule
    val composeRule = createComposeRule(
        effectContext = object : MotionDurationScale {
            override val scaleFactor: Float = 0f
        },
    )

    @Test
    fun `does not scale when animations are off`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .testTag("box")
                    .size(100.dp)
                    .pressScale(source)
                    .clickable(interactionSource = source, indication = null, onClick = {}),
            )
        }
        composeRule.onNodeWithTag("box").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1000L)

        assertEquals(1f, composeRule.onNodeWithTag("box").fetchSemanticsNode().config[PressScaleKey](), 0f)
    }
}
