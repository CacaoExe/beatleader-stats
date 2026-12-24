package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedActivityEvent
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedActivityScreen
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedActivityUiState
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedOwner
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedTabState
import io.github.nahaichukplaton.blstats.feature.search.follows.FollowsEvent
import io.github.nahaichukplaton.blstats.feature.search.follows.FollowsList
import io.github.nahaichukplaton.blstats.feature.search.follows.FollowsScreen
import io.github.nahaichukplaton.blstats.feature.search.follows.FollowsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val ScreenTag = "screen"
private const val LargeFont = 2f

/** Место между панелями приложения: в альбомной ориентации и на обычном телефоне. */
private val Landscape = DpSize(780.dp, 225.dp)
private val Portrait = DpSize(393.dp, 700.dp)

/** Ошибка на весь экран: «Retry» достижима на низком экране, а на обычном всё стоит на прежних местах. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h800dp")
class ErrorScrollTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(size: DpSize, fontScale: Float, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme { Box(Modifier.size(size).testTag(ScreenTag)) { content() } }
            }
        }
    }

    private fun assertRetryReachable() {
        composeRule.onNodeWithText("Retry").performScrollTo()
        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        assertTrue("Retry ends at ${retry.bottom}", retry.bottom <= Landscape.height)
        composeRule.onNodeWithText("Retry").performClick()
    }

    @Composable
    private fun Follows(onEvent: (FollowsEvent) -> Unit = {}) = FollowsScreen(
        state = FollowsUiState(following = FollowsList.Failed(DataError.Network)),
        onEvent = onEvent,
        onPlayerClick = {},
        onFindPlayer = {},
    )

    @Composable
    private fun Activity(onEvent: (FollowedActivityEvent) -> Unit = {}) = FollowedActivityScreen(
        state = FollowedActivityUiState(
            owner = FollowedOwner.Pinned("1"),
            scores = FollowedTabState(hasRefreshed = true, error = DataError.Network),
        ),
        onEvent = onEvent,
        onPlayerClick = {},
        onScoreClick = {},
        onFindPlayer = {},
    )

    @Composable
    private fun Search(state: SearchUiState, onEvent: (SearchEvent) -> Unit = {}) =
        SearchScreen(state = state, onEvent = onEvent, onPlayerClick = {})

    private val searchFailed = SearchUiState(query = "bob", results = SearchResults.Failed(DataError.Network))

    /** Выбор игрока для сравнения: не загрузились ни подписки, ни рейтинг. */
    private val suggestionsFailed = SearchUiState(
        following = FollowingSuggestions.Failed(DataError.Network),
        topPlayers = TopPlayers.Failed(DataError.Network),
    )

    @Test
    fun `retry of the follows is reachable in landscape`() {
        val events = mutableListOf<FollowsEvent>()
        show(Landscape, fontScale = 1f) { Follows(events::add) }

        assertRetryReachable()
        assertEquals(listOf<FollowsEvent>(FollowsEvent.Retry), events)
    }

    @Test
    fun `retry of the follows is reachable in landscape at font scale 2`() {
        val events = mutableListOf<FollowsEvent>()
        show(Landscape, LargeFont) { Follows(events::add) }

        assertRetryReachable()
        assertEquals(listOf<FollowsEvent>(FollowsEvent.Retry), events)
    }

    @Test
    fun `retry of the followed activity is reachable in landscape at font scale 2`() {
        val events = mutableListOf<FollowedActivityEvent>()
        show(Landscape, LargeFont) { Activity(events::add) }

        assertRetryReachable()
        assertEquals(listOf<FollowedActivityEvent>(FollowedActivityEvent.Refresh), events)
    }

    @Test
    fun `pulling the error of the followed activity refreshes it`() {
        val events = mutableListOf<FollowedActivityEvent>()
        show(Portrait, fontScale = 1f) { Activity(events::add) }

        composeRule.onNodeWithTag(ScreenTag).performTouchInput { swipeDown(startY = height * 0.3f) }
        composeRule.waitForIdle()

        assertEquals(listOf<FollowedActivityEvent>(FollowedActivityEvent.Refresh), events)
    }

    @Test
    fun `retry of a failed search is reachable in landscape at font scale 2`() {
        val events = mutableListOf<SearchEvent>()
        show(Landscape, LargeFont) { Search(searchFailed, events::add) }

        assertRetryReachable()
        assertEquals(listOf<SearchEvent>(SearchEvent.Retry), events)
    }

    @Test
    fun `retry of failed suggestions is reachable in landscape at font scale 2`() {
        val events = mutableListOf<SearchEvent>()
        show(Landscape, LargeFont) { Search(suggestionsFailed, events::add) }

        assertRetryReachable()
        assertEquals(listOf<SearchEvent>(SearchEvent.RetrySuggestions), events)
    }

    /** Ошибка стоит под шапкой экрана, а не по центру: прокрутка не должна её сдвинуть. */
    private fun assertErrorAtTop(content: @Composable () -> Unit) {
        show(Portrait, fontScale = 1f, content)
        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        assertTrue("Retry is at ${retry.top}", retry.bottom < Portrait.height / 2)
    }

    @Test
    fun `the follows error stays at the top in portrait`() = assertErrorAtTop { Follows() }

    @Test
    fun `the activity error stays at the top in portrait`() = assertErrorAtTop { Activity() }

    @Test
    fun `the search error stays at the top in portrait`() = assertErrorAtTop { Search(searchFailed) }

    @Test
    fun `the suggestions error stays at the top in portrait`() = assertErrorAtTop { Search(suggestionsFailed) }
}
