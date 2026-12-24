package io.github.nahaichukplaton.blstats.feature.clans.ranking

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import io.github.nahaichukplaton.blstats.feature.clans.enterTouchMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val Ranking = "ranking"
private const val Other = "other"
private const val PageSize = 20

/** Рейтинг на настоящей ViewModel и навигации; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ClanRankingRouteTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private lateinit var viewModel: ClanRankingViewModel
    private lateinit var hostView: View

    private val all = (1..100).map { SampleClans.ukr.copy(id = it, tag = "T$it", name = "Clan $it", rank = it) }
    private val mine = (1..40).map { SampleClans.ukr.copy(id = 200 + it, tag = "M$it", name = "Mine $it", rank = it) }
    private val myProfile = FakeMyProfileRepository("me")
    private val fake = FakeClanRepository(clans = all).apply { myClans.value = mine }

    /** Номера страниц рейтинга, за которыми ходили в сеть. */
    private val loadedPages = mutableListOf<Int>()

    /** Рейтинг страницами по [PageSize], как из сети. */
    private val paged = object : ClanRepository by fake {
        override fun observeClans(sort: ClanSort, search: String): Flow<PagingData<ClanSummary>> =
            Pager(PagingConfig(PageSize, initialLoadSize = PageSize, enablePlaceholders = false)) { Pages() }.flow
    }

    private inner class Pages : PagingSource<Int, ClanSummary>() {
        override fun getRefreshKey(state: PagingState<Int, ClanSummary>): Int? = null

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, ClanSummary> {
            val page = params.key ?: 0
            loadedPages += page
            val next = (page + 1).takeIf { it * PageSize < all.size }
            return LoadResult.Page(all.drop(page * PageSize).take(PageSize), prevKey = null, nextKey = next)
        }
    }

    private fun start(repository: ClanRepository = fake, handle: SavedStateHandle = SavedStateHandle()) {
        viewModel = ClanRankingViewModel(handle, repository, myProfile, FakeListPreferencesRepository())
        composeRule.setContent {
            navController = rememberNavController()
            hostView = LocalView.current
            BlStatsTheme {
                NavHost(navController, startDestination = Ranking) {
                    composable(Ranking) {
                        ClanRankingRoute(
                            onOpenClan = {},
                            onOpenGlobalMap = {},
                            onFindPlayer = { navController.navigate(Other) },
                            viewModel = viewModel,
                        )
                    }
                    composable(Other) {}
                }
            }
        }
    }

    private fun scrollTo(index: Int) = composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(index)

    private fun leaveAndReturn() {
        composeRule.runOnIdle { navController.navigate(Other) }
        composeRule.onAllNodesWithText("My clans").assertCountEquals(0)
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
    }

    @Test
    fun `return to the screen keeps the tab and its place`() {
        start()
        composeRule.onNodeWithText("My clans").performClick()
        scrollTo(20)

        leaveAndReturn()

        composeRule.onNodeWithText("Mine 20").assertIsDisplayed()
        scrollTo(0)
        composeRule.onNodeWithText("My clans").assertIsSelected()
        composeRule.onNodeWithText("All clans").performClick()
        scrollTo(20)
        leaveAndReturn()
        composeRule.onNodeWithText("Clan 20").assertIsDisplayed()
    }

    @Test
    fun `typing on my clans shows all clans and keeps the text`() {
        start()
        composeRule.onNodeWithText("My clans").performClick()
        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction()).performTextInput("clan")

        composeRule.onNodeWithText("All clans").assertIsSelected()
        composeRule.onNodeWithText("Clan 1").assertIsDisplayed()
        composeRule.onNodeWithText("clan").assertIsDisplayed().assertIsFocused()

        composeRule.onNodeWithText("My clans").performClick()

        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()
        composeRule.onAllNodesWithText("clan").assertCountEquals(0)
    }

    @Test
    fun `opening my clans takes focus away from the search`() {
        start()
        composeRule.runOnUiThread { enterTouchMode(hostView) }
        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.onNode(hasSetTextAction()).assertIsFocused()

        composeRule.onNodeWithText("My clans").performClick()

        composeRule.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    private fun open(tab: ClanRankingTab) {
        composeRule.runOnIdle { viewModel.onEvent(ClanRankingEvent.TabSelected(tab)) }
        composeRule.waitForIdle()
    }

    private fun waitForText(text: String) = composeRule.waitUntil(timeoutMillis = 10_000) {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `ranking is not loaded while my clans are open`() {
        start(paged, SavedStateHandle(mapOf("tab" to ClanRankingTab.Mine.name)))
        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()
        composeRule.onNodeWithText("Sort by: Captured maps").performClick()
        composeRule.onNodeWithText("Players").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Int>(), loadedPages)

        open(ClanRankingTab.All)

        waitForText("Clan 1")
        assertEquals(0, loadedPages.first())
    }

    @Test
    fun `ranking keeps its pages and place while my clans are open`() {
        start(paged)
        waitForText("Clan 1")
        // Каждая прокрутка догружает следующую страницу.
        listOf(20, 40, 60).forEach { index ->
            scrollTo(index)
            waitForText("Clan $index")
        }
        val loaded = loadedPages.toList()

        open(ClanRankingTab.Mine)
        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()
        open(ClanRankingTab.All)

        composeRule.onNodeWithText("Clan 60").assertIsDisplayed()
        assertEquals(loaded, loadedPages)
    }

    @Test
    fun `my clans show up after a profile is found and pinned`() {
        runBlocking { myProfile.setMyPlayerId(null) }
        start()
        composeRule.onNodeWithText("My clans").performClick()
        composeRule.onNodeWithText("Pin a profile").assertIsDisplayed()
        composeRule.onAllNodesWithText("Mine 1").assertCountEquals(0)

        composeRule.onNodeWithText("Find a player").performClick()
        composeRule.onAllNodesWithText("My clans").assertCountEquals(0)
        runBlocking { myProfile.setMyPlayerId("me") }
        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("My clans").assertIsSelected()
        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()
        composeRule.onAllNodesWithText("Pin a profile").assertCountEquals(0)
    }
}
