package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val SweepCardTag = "sweepCard"

/** Кадры за половину анимации: за один большой скачок часов анимации не успевают стартовать, поэтому идём кадрами. */
private const val HALF_ANIMATION_FRAMES = CardActionAnimationMillis / 2 / 16

@RunWith(RobolectricTestRunner::class)
class BlStatsCardActionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `action draws plain upright text with a divider line above it`() {
        composeRule.setContent { BlStatsTheme { BlStatsCardAction(text = "Plain", onClick = {}) } }

        // Видно сразу, без анимации: visible = true с самого начала.
        composeRule.onNodeWithTag(CardActionDividerTag).assertIsDisplayed()
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText("Plain").fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        val style = results.single().layoutInput.style
        assertEquals(FontWeight.Normal, style.fontWeight)
        assertEquals(FontStyle.Normal, style.fontStyle)
    }

    @Test
    fun `action is clickable and at least 32dp tall`() {
        var clicks = 0
        composeRule.setContent { BlStatsTheme { BlStatsCardAction(text = "Go", onClick = { clicks++ }) } }

        composeRule.onNodeWithTag(CardActionTag).assertHeightIsAtLeast(32.dp)
        composeRule.onNodeWithText("Go").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `hidden action has no divider and no text, and appears after the animation`() {
        val visible = mutableStateOf(false)
        composeRule.setContent {
            BlStatsTheme { BlStatsCardAction(text = "Go", onClick = {}, visible = visible.value) }
        }

        composeRule.onAllNodesWithTag(CardActionDividerTag, useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Go").assertCountEquals(0)

        composeRule.mainClock.autoAdvance = false
        visible.value = true
        composeRule.mainClock.advanceTimeByFrame()
        finishAnimation()

        composeRule.onNodeWithTag(CardActionDividerTag).assertIsDisplayed()
        composeRule.onNodeWithText("Go").assertIsDisplayed()
    }

    @Test
    fun `action hides again after the exit animation`() {
        val visible = mutableStateOf(true)
        composeRule.setContent {
            BlStatsTheme { BlStatsCardAction(text = "Go", onClick = {}, visible = visible.value) }
        }
        composeRule.onNodeWithText("Go").assertIsDisplayed()

        composeRule.mainClock.autoAdvance = false
        visible.value = false
        composeRule.mainClock.advanceTimeByFrame()
        finishAnimation()

        composeRule.onAllNodesWithText("Go").assertCountEquals(0)
    }

    private fun showSweep(sweep: CardActionSweep, visible: MutableState<Boolean>) {
        composeRule.setContent {
            BlStatsTheme {
                BlStatsCard(modifier = Modifier.width(300.dp).testTag(SweepCardTag)) {
                    BlStatsCardAction(text = "Go", onClick = {}, visible = visible.value, sweep = sweep)
                }
            }
        }
    }

    private fun cardBounds() = composeRule.onNodeWithTag(SweepCardTag).fetchSemanticsNode().boundsInRoot

    private fun dividerBounds() =
        composeRule.onNodeWithTag(CardActionDividerTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun startAnimation(visible: MutableState<Boolean>, target: Boolean) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { visible.value = target }
        repeat(HALF_ANIMATION_FRAMES) {
            composeRule.mainClock.advanceTimeByFrame()
            // Без обращения к дереву Robolectric не успевает пересобрать раскладку между кадрами.
            composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        }
    }

    private fun finishAnimation() {
        composeRule.mainClock.advanceTimeBy(CardActionAnimationMillis + 100L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    /** На середине линия прижата к своей стенке и короче карточки. */
    private fun assertPinnedAndNarrower(sweep: CardActionSweep, card: Rect, divider: Rect) {
        if (sweep == CardActionSweep.FromStart) {
            assertEquals(card.left, divider.left, 0.5f)
            assertTrue(divider.right < card.right - 1f)
        } else {
            assertEquals(card.right, divider.right, 0.5f)
            assertTrue(divider.left > card.left + 1f)
        }
        assertTrue(divider.right > divider.left)
    }

    private fun assertSweepsIn(sweep: CardActionSweep) {
        val visible = mutableStateOf(false)
        showSweep(sweep, visible)

        startAnimation(visible, true)
        val card = cardBounds()
        assertPinnedAndNarrower(sweep, card, dividerBounds())

        finishAnimation()
        val full = dividerBounds()
        assertEquals(card.left, full.left, 0.5f)
        assertEquals(card.right, full.right, 0.5f)
    }

    private fun assertSweepsOut(sweep: CardActionSweep) {
        val visible = mutableStateOf(true)
        showSweep(sweep, visible)
        val card = cardBounds()
        assertEquals(card.width, dividerBounds().width, 0.5f)

        startAnimation(visible, false)
        assertPinnedAndNarrower(sweep, card, dividerBounds())

        finishAnimation()
        composeRule.onAllNodesWithTag(CardActionDividerTag, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `divider sweeps in from the start wall and ends full width`() = assertSweepsIn(CardActionSweep.FromStart)

    @Test
    fun `divider sweeps in from the end wall and ends full width`() = assertSweepsIn(CardActionSweep.FromEnd)

    @Test
    fun `divider sweeps back to the start wall on exit and disappears`() = assertSweepsOut(CardActionSweep.FromStart)

    @Test
    fun `divider sweeps back to the end wall on exit and disappears`() = assertSweepsOut(CardActionSweep.FromEnd)
}
