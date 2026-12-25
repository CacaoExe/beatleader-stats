package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ScoresLoadingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun loadStates(
        refresh: LoadState = LoadState.NotLoading(false),
        append: LoadState = LoadState.NotLoading(false),
    ) = LoadStates(refresh = refresh, prepend = LoadState.NotLoading(true), append = append)

    private fun showSection(data: PagingData<Score>, state: ScoresUiState = ScoresUiState()) {
        // Шиммер заглушек анимируется бесконечно: без остановки часов тест не дождался бы покоя.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                val scores = flowOf(data).collectAsLazyPagingItems()
                LazyColumn {
                    scoresSectionItems(state = state, scores = scores, onEvent = {}, onScoreClick = {})
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun announced(description: String) = composeRule.onAllNodes(hasContentDescription(description))

    @Test
    fun `first load announces one description for the whole skeleton list`() {
        showSection(PagingData.empty(sourceLoadStates = loadStates(refresh = LoadState.Loading)))

        announced("Loading scores").assertCountEquals(1)
    }

    @Test
    fun `loaded list has no loading description`() {
        showSection(PagingData.from(SampleData.scores, sourceLoadStates = loadStates()))

        announced("Loading scores").assertCountEquals(0)
        announced("Loading more").assertCountEquals(0)
    }

    @Test
    fun `next page loading announces one description under the rows`() {
        // Одна строка, чтобы индикатор внизу попал в окно: LazyColumn не собирает то, что за экраном.
        val appending = loadStates(append = LoadState.Loading)
        showSection(PagingData.from(SampleData.scores.take(1), sourceLoadStates = appending))

        announced("Loading more").assertCountEquals(1)
        announced("Loading scores").assertCountEquals(0)
    }

    @Test
    fun `append retry has a tall enough tap area and calls the retry`() {
        var retries = 0
        composeRule.setContent {
            BlStatsTheme { AppendError(error = DataError.Network, onRetry = { retries++ }) }
        }

        composeRule.onNodeWithText("Retry").assertHeightIsAtLeast(48.dp)
        composeRule.onAllNodes(hasText("Retry")).assertCountEquals(1)
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(1, retries)
    }

    @Test
    fun `sort label is not shown until the saved sort is read`() {
        showSection(PagingData.empty(sourceLoadStates = loadStates()), ScoresUiState(sortPending = true))

        composeRule.onAllNodes(hasText("Sort by", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `sort menu keeps its place while the saved sort is read`() {
        var state by mutableStateOf(ScoresUiState(sortPending = true))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                val scores = flowOf(PagingData.empty<Score>(sourceLoadStates = loadStates())).collectAsLazyPagingItems()
                LazyColumn { scoresSectionItems(state = state, scores = scores, onEvent = {}, onScoreClick = {}) }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        val before = composeRule.onNodeWithText("No scores yet").getUnclippedBoundsInRoot()

        state = ScoresUiState()
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }

        composeRule.onNodeWithText("Sort by: Date").assertIsDisplayed()
        assertEquals(before, composeRule.onNodeWithText("No scores yet").getUnclippedBoundsInRoot())
    }

    @Test
    fun `sort menu does not open by a tap while the saved sort is read`() {
        var state by mutableStateOf(ScoresUiState())
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                val scores = flowOf(PagingData.empty<Score>(sourceLoadStates = loadStates())).collectAsLazyPagingItems()
                LazyColumn { scoresSectionItems(state = state, scores = scores, onEvent = {}, onScoreClick = {}) }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        val chip = composeRule.onNodeWithText("Sort by: Date").fetchSemanticsNode().boundsInRoot.center
        fun tapChip() {
            composeRule.onAllNodes(isRoot())[0].performTouchInput { click(chip) }
            repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        }

        state = ScoresUiState(sortPending = true)
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
        tapChip()
        state = ScoresUiState()
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.onAllNodes(hasText("Stars")).assertCountEquals(0)

        // То же нажатие открывает меню, когда сортировка известна: выше оно попадало в кнопку.
        tapChip()
        composeRule.onAllNodes(hasText("Stars")).assertCountEquals(1)
    }
}
