package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class SearchScreenCountryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<SearchEvent>()
    private val frenchman = Player(
        id = "1",
        name = "Pierre",
        avatarUrl = null,
        country = "FR",
        pp = 20_000.0,
        rank = 1_234,
        countryRank = 7,
        clans = listOf(Clan(1, "BEAT", "#ff8800")),
    )

    private fun show(state: SearchUiState) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                SearchScreen(state = state, onEvent = { events += it }, onPlayerClick = {})
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun leaderboard(
        myCountry: String? = "FR",
        scope: RankingScope = RankingScope.Global,
        query: String = "",
        results: SearchResults = SearchResults.Idle,
    ) = SearchUiState(
        query = query,
        results = results,
        following = FollowingSuggestions.Hidden,
        topPlayers = TopPlayers.Loaded(listOf(frenchman)),
        myCountry = myCountry,
        rankingScope = scope,
    )

    private fun texts(text: String) = composeRule.onAllNodesWithText(text)

    @Test
    fun `switch with Global and the country is shown above the global ranking`() {
        show(leaderboard())

        composeRule.onNodeWithText("Global").assertIsDisplayed()
        composeRule.onNodeWithText("\uD83C\uDDEB\uD83C\uDDF7 FR").assertIsDisplayed()
        composeRule.onNodeWithText("Global ranking").assertIsDisplayed()
        composeRule.onNodeWithText("#1,234 · 20,000.00pp").assertIsDisplayed()
    }

    @Test
    fun `switch is hidden without a known country`() {
        show(leaderboard(myCountry = null))

        assertEquals(0, texts("Global").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Global ranking").assertIsDisplayed()
    }

    @Test
    fun `country mode renames the section and leads with the country rank`() {
        show(leaderboard(scope = RankingScope.Country))

        composeRule.onNodeWithText("France ranking").assertIsDisplayed()
        assertEquals(0, texts("Global ranking").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("#7 · 20,000.00pp").assertIsDisplayed()
        composeRule.onNodeWithText("Global #1,234").assertIsDisplayed()
    }

    @Test
    fun `a stored country choice without a known country keeps the global title`() {
        show(leaderboard(myCountry = null, scope = RankingScope.Country))

        composeRule.onNodeWithText("Global ranking").assertIsDisplayed()
        composeRule.onNodeWithText("#1,234 · 20,000.00pp").assertIsDisplayed()
    }

    @Test
    fun `pending ranking shows no title while the country resolves`() {
        show(
            leaderboard(myCountry = null, scope = RankingScope.Country)
                .copy(topPlayers = TopPlayers.Loading, rankingPending = true),
        )

        assertEquals(0, texts("Global ranking").fetchSemanticsNodes().size)
        assertEquals(0, texts("Ukraine ranking").fetchSemanticsNodes().size)
    }

    @Test
    fun `tapping the other segment reports the scope`() {
        show(leaderboard())

        composeRule.onNodeWithText("\uD83C\uDDEB\uD83C\uDDF7 FR").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.RankingScopeSelected(RankingScope.Country)), events)
    }

    @Test
    fun `switch is replaced by search results while a query is active`() {
        show(leaderboard(query = "pie", results = SearchResults.Loaded(listOf(frenchman))))

        assertEquals(0, texts("Global").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("#1,234 · 20,000.00pp").assertIsDisplayed()
    }

    @Test
    fun `country mode does not change how search results look`() {
        val found = SearchResults.Loaded(listOf(frenchman))
        show(leaderboard(scope = RankingScope.Country, query = "pie", results = found))

        composeRule.onNodeWithText("#1,234 · 20,000.00pp").assertIsDisplayed()
    }

    @Test
    fun `my row is marked in the global ranking`() {
        show(leaderboard().copy(myPlayerId = frenchman.id))

        composeRule.onNodeWithText("You").assertIsDisplayed()
    }

    @Test
    fun `my row is marked in the country ranking`() {
        show(leaderboard(scope = RankingScope.Country).copy(myPlayerId = frenchman.id))

        composeRule.onNodeWithText("France ranking").assertIsDisplayed()
        composeRule.onNodeWithText("You").assertIsDisplayed()
    }

    @Test
    fun `rows of other players are not marked`() {
        show(leaderboard().copy(myPlayerId = "2"))

        assertEquals(0, texts("You").fetchSemanticsNodes().size)
    }

    @Test
    fun `search results do not mark my row`() {
        val found = SearchResults.Loaded(listOf(frenchman))
        show(leaderboard(query = "pie", results = found).copy(myPlayerId = frenchman.id))

        assertEquals(0, texts("You").fetchSemanticsNodes().size)
    }
}

/** Ширина текста меряется только в NATIVE: в LEGACY Robolectric меряет текст фиктивно. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp")
class SearchScreenSwitchLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val flagLabel = "\uD83C\uDDEB\uD83C\uDDF7 FR"

    @Test
    fun `switch labels are not clipped on a 360dp screen at font scale 1_3`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                BlStatsTheme {
                    Box(Modifier.width(360.dp)) {
                        SearchScreen(
                            state = SearchUiState(
                                following = FollowingSuggestions.Hidden,
                                topPlayers = TopPlayers.Loaded(emptyList()),
                                myCountry = "FR",
                            ),
                            onEvent = {},
                            onPlayerClick = {},
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        listOf("Global", flagLabel).forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals("'$label' wraps", 1, layout.lineCount)
            assertFalse("'$label' is ellipsized", layout.isLineEllipsized(0))
            val needed = layout.getLineRight(0) - layout.getLineLeft(0)
            assertTrue("'$label' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        }
    }
}
