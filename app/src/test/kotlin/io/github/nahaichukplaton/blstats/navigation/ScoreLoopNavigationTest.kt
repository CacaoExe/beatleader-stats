package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.profile.navigation.navigateToProfile
import io.github.nahaichukplaton.blstats.feature.scores.navigation.MapLeaderboardDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.navigateToMapLeaderboard
import io.github.nahaichukplaton.blstats.feature.scores.navigation.navigateToScoreDetails
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Переходы со страницы скора к автору и к лидерборду карты не должны копить цепочку одинаковых экранов. */
@RunWith(RobolectricTestRunner::class)
class ScoreLoopNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun start() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeDestination) {
                composable<HomeDestination> {}
                composable<ProfileDestination> {}
                composable<ScoreDetailsDestination> {}
                composable<MapLeaderboardDestination> {}
            }
        }
    }

    private fun stack(): List<Any> = navController.currentBackStack.value.mapNotNull {
        when {
            it.destination.hasRoute<ProfileDestination>() -> it.toRoute<ProfileDestination>()
            it.destination.hasRoute<ScoreDetailsDestination>() -> it.toRoute<ScoreDetailsDestination>()
            it.destination.hasRoute<MapLeaderboardDestination>() -> it.toRoute<MapLeaderboardDestination>()
            else -> null
        }
    }

    @Test
    fun `profile to score and back to its author keeps one profile entry`() {
        start()
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { navController.navigateToScoreDetails(1) }
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { assertEquals(listOf<Any>(ProfileDestination("X")), stack()) }
    }

    @Test
    fun `leaderboard to score and back to the same leaderboard keeps one entry`() {
        start()
        composeRule.runOnIdle { navController.navigateToMapLeaderboard("b1") }
        val opened = composeRule.runOnIdle { navController.currentBackStackEntry?.id }
        repeat(3) { round ->
            composeRule.runOnIdle { navController.navigateToScoreDetails(round.toLong()) }
            composeRule.runOnIdle { navController.navigateToMapLeaderboard("b1") }
        }
        composeRule.runOnIdle {
            assertEquals(listOf<Any>(MapLeaderboardDestination("b1")), stack())
            assertEquals("it must be the same screen", opened, navController.currentBackStackEntry?.id)
        }
    }

    @Test
    fun `leaderboard of another map opens as a new screen`() {
        start()
        composeRule.runOnIdle { navController.navigateToMapLeaderboard("b1") }
        composeRule.runOnIdle { navController.navigateToScoreDetails(1) }
        composeRule.runOnIdle { navController.navigateToMapLeaderboard("b2") }
        composeRule.runOnIdle {
            assertEquals(
                listOf(MapLeaderboardDestination("b1"), ScoreDetailsDestination(1), MapLeaderboardDestination("b2")),
                stack(),
            )
        }
    }

    @Test
    fun `same leaderboard deeper in the stack keeps the screens above it`() {
        start()
        composeRule.runOnIdle { navController.navigateToMapLeaderboard("b1") }
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { navController.navigateToScoreDetails(1) }
        composeRule.runOnIdle { navController.navigateToMapLeaderboard("b1") }
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    MapLeaderboardDestination("b1"),
                    ProfileDestination("X"),
                    ScoreDetailsDestination(1),
                    MapLeaderboardDestination("b1"),
                ),
                stack(),
            )
        }
    }

    @Test
    fun `score from a leaderboard to its author stops growing after the first profile`() {
        start()
        composeRule.runOnIdle { navController.navigateToMapLeaderboard("b1") }
        repeat(3) {
            composeRule.runOnIdle { navController.navigateToScoreDetails(1) }
            composeRule.runOnIdle { navController.navigateToProfile("X") }
        }
        composeRule.runOnIdle {
            assertEquals(
                listOf(MapLeaderboardDestination("b1"), ScoreDetailsDestination(1), ProfileDestination("X")),
                stack(),
            )
        }
    }
}
