package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanRankingDestination
import io.github.nahaichukplaton.blstats.feature.clans.navigation.GlobalMapDestination
import io.github.nahaichukplaton.blstats.feature.clans.navigation.navigateToGlobalMap
import io.github.nahaichukplaton.blstats.feature.clans.ranking.ClanRankingRoute
import io.github.nahaichukplaton.blstats.feature.clans.ranking.ClanRankingViewModel
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Путь «рейтинг кланов → карта захватов → клан» на настоящих Route; Hilt заменён готовыми ViewModel. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class GlobalMapNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = FakeClanRepository(clans = SampleClans.summaries, globalMap = SampleGlobalMap.tiny)
    private val openedClans = mutableListOf<String>()
    private lateinit var navController: NavHostController

    private fun start() {
        val ranking = ClanRankingViewModel(
            SavedStateHandle(),
            repository,
            FakeMyProfileRepository(),
            FakeListPreferencesRepository(),
        )
        val map = GlobalMapViewModel(repository, Dispatchers.Unconfined)
        composeRule.setContent {
            navController = rememberNavController()
            BlStatsTheme {
                NavHost(navController, startDestination = ClanRankingDestination) {
                    composable<ClanRankingDestination> {
                        ClanRankingRoute(
                            onOpenClan = {},
                            onOpenGlobalMap = { navController.navigateToGlobalMap() },
                            onFindPlayer = {},
                            viewModel = ranking,
                        )
                    }
                    composable<GlobalMapDestination> {
                        GlobalMapRoute(onOpenMapLeaderboard = {}, onOpenClan = openedClans::add, viewModel = map)
                    }
                }
            }
        }
    }

    @Test
    fun `button above the ranking opens the map and its list leads to a clan`() {
        start()

        composeRule.onNodeWithText("Global map").performClick()

        composeRule.onNodeWithTag(CaptureMapTag).assertIsDisplayed()
        composeRule.onNodeWithText("Show clans").performClick()
        composeRule.onNodeWithText("GENX").performClick()
        assertEquals(listOf("GENX"), openedClans)
    }

    @Test
    fun `second tap does not stack the map and back returns to the ranking`() {
        start()
        composeRule.runOnIdle {
            navController.navigateToGlobalMap()
            navController.navigateToGlobalMap()
        }
        composeRule.runOnIdle {
            assertTrue(navController.currentDestination?.hasRoute<GlobalMapDestination>() == true)
            navController.popBackStack()
        }
        composeRule.runOnIdle {
            assertTrue(navController.currentDestination?.hasRoute<ClanRankingDestination>() == true)
        }
    }
}
