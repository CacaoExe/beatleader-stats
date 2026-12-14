package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchScreenEmptyTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(state: SearchUiState) {
        composeRule.setContent {
            BlStatsTheme { SearchScreen(state = state, onEvent = {}, onPlayerClick = {}) }
        }
    }

    @Test
    fun `the empty state names the query that was searched`() {
        show(SearchUiState(query = "nobody", results = SearchResults.Empty("nobody")))

        composeRule.onNodeWithText("Nothing matches “nobody”.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the empty state keeps the old query while the field already holds a newer text`() {
        show(SearchUiState(query = "nobody at all", results = SearchResults.Empty("nobody")))

        composeRule.onNodeWithText("Nothing matches “nobody”.", substring = true).assertIsDisplayed()
        val newer = composeRule.onAllNodesWithText("Nothing matches “nobody at all”", substring = true)
        assertEquals(0, newer.fetchSemanticsNodes().size)
    }
}
