package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val Title = "Pin a profile"
private const val Description =
    "My clans are taken from your pinned profile. Open your profile and tap the pin icon."
private const val Button = "Find a player"

/** «My clans» без закреплённого профиля. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MyClansHintTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<ClanRankingEvent>()
    private var state by mutableStateOf(
        ClanRankingUiState(sort = ClanSort.Captured, tab = ClanRankingTab.Mine, needsProfile = true),
    )

    private fun show(fontScale: Float = 1f) = composeRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            BlStatsTheme { ClanRankingScreen(state = state, shown = null, clans = null, onEvent = events::add) }
        }
    }

    @Test
    fun `without a profile the tab tells how to pin one`() {
        show()

        composeRule.onNodeWithText(Title).assertIsDisplayed()
        composeRule.onNodeWithText(Description).assertIsDisplayed()
        composeRule.onAllNodesWithText("No clans to show").assertCountEquals(0)
        composeRule.onAllNodesWithText("Retry").assertCountEquals(0)
        composeRule.onNodeWithText(Button).performClick()
        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.FindPlayer), events)
    }

    @Test
    fun `pinned profile without clans offers a retry instead`() {
        state = state.copy(needsProfile = false, myClans = emptyList())
        show()

        composeRule.onNodeWithText("No clans to show").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed()
        composeRule.onAllNodesWithText(Title).assertCountEquals(0)
        composeRule.onAllNodesWithText(Button).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun `button is reachable on a small screen at the largest font`() {
        show(fontScale = 2f)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(Button))
        listOf(Title, Description, Button).forEach(::assertNotCut)
        composeRule.onNodeWithText(Button).performClick()
        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.FindPlayer), events)
    }

    private fun assertNotCut(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val lines = layout.multiParagraph
        assertFalse("'$text' is cut", lines.didExceedMaxLines)
        assertTrue("'$text' breaks inside a word", lines.minIntrinsicWidth <= layout.size.width + 1)
    }
}
