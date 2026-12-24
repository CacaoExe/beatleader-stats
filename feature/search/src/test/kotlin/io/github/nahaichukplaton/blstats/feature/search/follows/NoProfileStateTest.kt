package io.github.nahaichukplaton.blstats.feature.search.follows

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.search.PreviewPlayers
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedActivityScreen
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedActivityUiState
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedOwner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val FollowsText =
    "Follows are taken from your pinned profile. Find yourself and tap the pin icon."
private const val ActivityText =
    "Activity is taken from your pinned profile. Find yourself and tap the pin icon."
private const val FindPlayer = "Find a player"

/** Подписки и активность без закреплённого профиля: один и тот же пустой экран с разным текстом. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h852dp")
class NoProfileStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var findPlayerClicks = 0

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme { content() }
            }
        }
    }

    @Composable
    private fun Follows(
        state: FollowsUiState = FollowsUiState(following = FollowsList.NoProfile, followers = FollowsList.NoProfile),
    ) {
        FollowsScreen(state = state, onEvent = {}, onPlayerClick = {}, onFindPlayer = { findPlayerClicks++ })
    }

    @Composable
    private fun Activity() {
        FollowedActivityScreen(
            state = FollowedActivityUiState(owner = FollowedOwner.NotPinned),
            onEvent = {},
            onPlayerClick = {},
            onScoreClick = {},
            onFindPlayer = { findPlayerClicks++ },
        )
    }

    private fun assertOffersToFindPlayer(description: String) {
        composeRule.onNodeWithText("Pin a profile").assertIsDisplayed()
        composeRule.onNodeWithText(description).assertIsDisplayed()
        val button = composeRule.onNodeWithText(FindPlayer).assertIsDisplayed()
        val touch = button.fetchSemanticsNode().touchBoundsInRoot
        assertTrue("touch height ${touch.height}", touch.height >= with(composeRule.density) { 48.dp.toPx() })
        button.performClick()
        assertEquals(1, findPlayerClicks)
    }

    @Test
    fun `follows without a profile offer to find a player`() {
        show { Follows() }

        assertOffersToFindPlayer(FollowsText)
    }

    @Test
    fun `activity without a profile offers to find a player`() {
        show { Activity() }

        assertOffersToFindPlayer(ActivityText)
    }

    @Test
    fun `follows of a pinned profile have no button`() {
        show { Follows(FollowsUiState(following = FollowsList.Loaded(PreviewPlayers.following))) }

        composeRule.onNodeWithText(FindPlayer).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `follows are not cut on a narrow screen with the largest font`() {
        show(fontScale = 2f) { Follows() }

        listOf("Pin a profile", FollowsText, FindPlayer).forEach(::assertNotCut)
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `activity is not cut on a narrow screen with the largest font`() {
        show(fontScale = 2f) { Activity() }

        listOf("Pin a profile", ActivityText, FindPlayer).forEach(::assertNotCut)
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
