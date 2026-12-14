package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryRevealTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ltr reveal grows from the left edge`() {
        val bounds = Rect(40f, 10f, 240f, 110f)
        assertEquals(Rect(40f, 10f, 40f, 110f), revealRect(bounds, 0f, isLtr = true))
        assertEquals(Rect(40f, 10f, 140f, 110f), revealRect(bounds, 0.5f, isLtr = true))
        assertEquals(Rect(40f, 10f, 240f, 110f), revealRect(bounds, 1f, isLtr = true))
    }

    @Test
    fun `rtl reveal grows from the right edge`() {
        val bounds = Rect(40f, 10f, 240f, 110f)
        assertEquals(Rect(240f, 10f, 240f, 110f), revealRect(bounds, 0f, isLtr = false))
        assertEquals(Rect(140f, 10f, 240f, 110f), revealRect(bounds, 0.5f, isLtr = false))
        assertEquals(Rect(40f, 10f, 240f, 110f), revealRect(bounds, 1f, isLtr = false))
    }

    @Test
    fun `reveal clamps progress and pads only vertically`() {
        val bounds = Rect(40f, 10f, 240f, 110f)
        assertEquals(Rect(40f, 10f, 40f, 110f), revealRect(bounds, -0.3f, isLtr = true))
        assertEquals(Rect(40f, 10f, 240f, 110f), revealRect(bounds, 1.4f, isLtr = true))
        assertEquals(Rect(40f, 6f, 140f, 114f), revealRect(bounds, 0.5f, isLtr = true, verticalPadding = 4f))
    }

    @Test
    fun `first display draws the line on and ends fully revealed`() {
        lateinit var progress: Animatable<Float, AnimationVector1D>
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { progress = rememberHistoryReveal(ChartMode.Rank, visible = true) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(100)
        val midway = progress.value
        assertTrue("line must be partly revealed, was $midway", midway > 0f && midway < 1f)
        composeRule.mainClock.advanceTimeBy(300)
        assertTrue("progress must keep growing, was ${progress.value} after $midway", progress.value > midway)
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong() + 100)
        assertEquals(1f, progress.value, 0f)
    }

    @Test
    fun `line stays hidden until the chart is visible`() {
        var visible by mutableStateOf(false)
        lateinit var progress: Animatable<Float, AnimationVector1D>
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { progress = rememberHistoryReveal(ChartMode.Rank, visible) }
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong() + 500)
        assertEquals(0f, progress.value, 0f)

        composeRule.runOnUiThread {
            visible = true
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(100)
        assertTrue("line must start once visible, was ${progress.value}", progress.value > 0f)
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong() + 100)
        assertEquals(1f, progress.value, 0f)
    }

    @Test
    fun `switching the mode draws the new line on again`() {
        var mode by mutableStateOf(ChartMode.Rank)
        lateinit var progress: Animatable<Float, AnimationVector1D>
        composeRule.setContent { progress = rememberHistoryReveal(mode, visible = true) }
        composeRule.waitForIdle()
        assertEquals(1f, progress.value, 0f)

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            mode = ChartMode.Pp
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(100)
        assertTrue("new line must restart, was ${progress.value}", progress.value < 1f)
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong() + 100)
        assertEquals(1f, progress.value, 0f)
    }

    @Test
    fun `switching back mid-animation does not leave the line half drawn`() {
        var mode by mutableStateOf(ChartMode.Rank)
        lateinit var progress: Animatable<Float, AnimationVector1D>
        composeRule.setContent { progress = rememberHistoryReveal(mode, visible = true) }
        composeRule.waitForIdle()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            mode = ChartMode.Pp
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(300)
        assertTrue(progress.value < 1f)
        composeRule.runOnUiThread {
            mode = ChartMode.Rank
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong() + 100)
        assertEquals(1f, progress.value, 0f)
    }

    @Test
    fun `recreated composition does not replay the animation`() {
        val restoration = StateRestorationTester(composeRule)
        lateinit var progress: Animatable<Float, AnimationVector1D>
        restoration.setContent { progress = rememberHistoryReveal(ChartMode.Rank, visible = true) }
        composeRule.waitForIdle()
        assertEquals(1f, progress.value, 0f)

        composeRule.mainClock.autoAdvance = false
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(1f, progress.value, 0f)
        composeRule.mainClock.advanceTimeBy(100)
        assertEquals(1f, progress.value, 0f)
    }
}
