package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ClanRankingScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(
        data: PagingData<ClanSummary> = PagingData.from(SampleClans.summaries),
        onEvent: (ClanRankingEvent) -> Unit = {},
        onOpenGlobalMap: () -> Unit = {},
    ) {
        composeRule.setContent {
            BlStatsTheme {
                ClanRankingScreen(
                    clans = flowOf(data).collectAsLazyPagingItems(),
                    onEvent = onEvent,
                    onOpenGlobalMap = onOpenGlobalMap,
                )
            }
        }
    }

    @Test
    fun `row shows rank, tag, name, pp and players`() {
        show()

        composeRule.onNodeWithText("#3").assertIsDisplayed()
        composeRule.onNodeWithText("UKR").assertIsDisplayed()
        composeRule.onNodeWithText("Ukrainian Saber Community").assertIsDisplayed()
        composeRule.onNodeWithText("123,456.78pp").assertIsDisplayed()
        composeRule.onNodeWithText("142 players").assertIsDisplayed()
    }

    @Test
    fun `tap on a row opens that clan`() {
        val events = mutableListOf<ClanRankingEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithText("Cats").performClick()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.OpenClan("CATT")), events)
    }

    @Test
    fun `global map button is there even when the ranking is empty`() {
        var opened = 0
        show(data = PagingData.empty(sourceLoadStates = notLoading()), onOpenGlobalMap = { opened++ })

        composeRule.onNodeWithText("Global map").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `empty ranking shows the empty state`() {
        show(data = PagingData.empty(sourceLoadStates = notLoading()))

        composeRule.onNodeWithText("No clans yet").assertIsDisplayed()
    }

    @Test
    fun `failed load shows the error and retry`() {
        val failed = LoadState.Error(DataErrorException(DataError.Network))
        show(
            data = PagingData.empty(
                sourceLoadStates = LoadStates(refresh = failed, prepend = notLoadingState, append = notLoadingState),
            ),
        )

        composeRule.onNodeWithText("Retry").assertIsDisplayed()
    }

    private val notLoadingState = LoadState.NotLoading(endOfPaginationReached = true)

    private fun notLoading() =
        LoadStates(refresh = notLoadingState, prepend = notLoadingState, append = notLoadingState)
}
