package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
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
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val Ranking = "ranking"
private const val Other = "other"

/** Рейтинг на настоящей ViewModel и навигации; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ClanRankingRouteTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun start() {
        val all = (1..40).map { SampleClans.ukr.copy(id = it, tag = "T$it", name = "Clan $it", rank = it) }
        val mine = (1..40).map { SampleClans.ukr.copy(id = 100 + it, tag = "M$it", name = "Mine $it", rank = it) }
        val repository = FakeClanRepository(clans = all).apply { myClans.value = mine }
        val viewModel = ClanRankingViewModel(SavedStateHandle(), repository, FakeListPreferencesRepository())
        composeRule.setContent {
            navController = rememberNavController()
            BlStatsTheme {
                NavHost(navController, startDestination = Ranking) {
                    composable(Ranking) {
                        ClanRankingRoute(onOpenClan = {}, onOpenGlobalMap = {}, viewModel = viewModel)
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
        composeRule.onNodeWithText("clan").assertIsDisplayed()

        composeRule.onNodeWithText("My clans").performClick()

        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()
        composeRule.onAllNodesWithText("clan").assertCountEquals(0)
    }
}
