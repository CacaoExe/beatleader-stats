package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.profile.navigation.navigateToProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ComparePickGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun openPickScreen() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeDestination) {
                composable<HomeDestination> {}
                composable<CompareDestination> {}
                composable<ComparePickDestination> {}
                composable<ProfileDestination> {}
            }
        }
        composeRule.runOnIdle { navController.navigate(CompareDestination()) }
        composeRule.runOnIdle { navController.navigate(ComparePickDestination("A")) }
    }

    @Test
    fun `second pick tap does not close the compare screen`() {
        openPickScreen()
        composeRule.runOnIdle {
            navController.finishPlayerPick(slot = "A", playerId = "1")
            navController.finishPlayerPick(slot = "A", playerId = "2")
        }
        composeRule.runOnIdle {
            assertTrue(navController.currentDestination?.hasRoute<CompareDestination>() == true)
            assertEquals(
                "1",
                navController.currentBackStackEntry?.savedStateHandle?.get<String>("picked_player_A"),
            )
        }
    }

    @Test
    fun `repeated profile tap opens one screen but another player stacks`() {
        openPickScreen()
        composeRule.runOnIdle {
            navController.navigateToProfile("1")
            navController.navigateToProfile("1")
            navController.navigateToProfile("2")
        }
        composeRule.runOnIdle {
            val profiles = navController.currentBackStack.value
                .filter { it.destination.hasRoute<ProfileDestination>() }
            assertEquals(2, profiles.size)
        }
    }
}
