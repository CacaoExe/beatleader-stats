package io.github.nahaichukplaton.blstats.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val CardTitle = "Find your profile"
private const val CardText = "Pin it to see your follows, their new scores and your clans."
private const val CardButton = "Find a player"
private val TileTitles = listOf("Leaderboard", "Clans", "Following and followers", "Followed Activity", "Compare")

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h852dp")
class FindProfileCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<HomeEvent>()
    private var state by mutableStateOf(HomeUiState(showFindProfile = true))

    private fun show(fontScale: Float = 1f) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme { HomeScreen(state = state, onEvent = { events += it }) }
            }
        }
    }

    private fun tileBounds() = TileTitles.map { composeRule.onNode(hasClickAction() and hasText(it)).getBoundsInRoot() }

    @Test
    fun `the button asks to find a player`() {
        show()

        composeRule.onNodeWithText(CardText).assertIsDisplayed()
        composeRule.onNodeWithText(CardButton).assertHeightIsAtLeast(44.dp).performClick()

        assertEquals(listOf<HomeEvent>(HomeEvent.FindPlayer), events)
    }

    @Test
    fun `the touch target of the button is at least 48dp`() {
        show()

        val touch = composeRule.onNodeWithText(CardButton).fetchSemanticsNode().touchBoundsInRoot
        assertTrue("touch height ${touch.height}", touch.height >= with(composeRule.density) { 48.dp.toPx() })
    }

    @Test
    fun `the title is a heading`() {
        show()

        composeRule.onNode(isHeading() and hasText(CardTitle)).assertIsDisplayed()
    }

    @Test
    fun `the card stands above the tiles and does not change them`() {
        show()
        val button = composeRule.onNodeWithText(CardButton).getBoundsInRoot()
        val withCard = tileBounds()
        assertTrue("card is not above the tiles", button.bottom < withCard.first().top)

        composeRule.runOnIdle { state = HomeUiState(showFindProfile = false) }

        composeRule.onNodeWithText(CardTitle).assertDoesNotExist()
        composeRule.onNodeWithText(CardButton).assertDoesNotExist()
        val withoutCard = tileBounds()
        val shift = withCard.first().top - withoutCard.first().top
        withCard.zip(withoutCard).forEach { (with, without) ->
            assertEquals(without.left.value, with.left.value, 0.5f)
            assertEquals(without.right.value, with.right.value, 0.5f)
            assertEquals((without.top + shift).value, with.top.value, 0.5f)
            assertEquals((without.bottom + shift).value, with.bottom.value, 0.5f)
        }
    }

    @Test
    fun `there is no card by default`() {
        state = HomeUiState()
        show()

        composeRule.onNodeWithText(CardTitle).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `nothing is cut on a narrow screen with the largest font`() {
        show(fontScale = 2f)

        listOf(CardTitle, CardText, CardButton, "Compare").forEach(::assertNotCut)
    }

    /** Текст целиком внутри своего узла и без многоточия. */
    private fun assertNotCut(text: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).performScrollTo()
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        val semantics = node.fetchSemanticsNode()
        semantics.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertFalse("'$text' has more lines than allowed", layout.multiParagraph.didExceedMaxLines)
        assertFalse("'$text' ends with an ellipsis", layout.isLineEllipsized(layout.lineCount - 1))
        val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
        assertTrue("'$text' is wider than its node: $widest", widest <= semantics.size.width + 1f)
        assertTrue("'$text' is cut", semantics.size.height >= layout.multiParagraph.height.toInt())
        // Обрезка родителями: видимая часть узла не меньше самого узла.
        assertEquals("'$text' is clipped", semantics.size.height.toFloat(), semantics.boundsInRoot.height, 1f)
    }
}
