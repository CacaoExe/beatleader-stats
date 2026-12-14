package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CompareLinkNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun start() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeDestination) {
                composable<HomeDestination> {}
                composable<CompareDestination> {}
            }
        }
    }

    private fun current(): CompareDestination = checkNotNull(navController.currentBackStackEntry).toRoute()

    @Test
    fun `a link opens the compare screen with its pair`() {
        start()
        composeRule.runOnIdle { navController.navigateToCompare("1", "2") }
        composeRule.runOnIdle { assertEquals(CompareDestination("1", "2"), current()) }
    }

    @Test
    fun `a link with another pair replaces what an open compare screen shows`() {
        start()
        composeRule.runOnIdle { navController.navigate(CompareDestination("1", "2")) }
        composeRule.runOnIdle { navController.navigateToCompare("3", "4") }
        composeRule.runOnIdle { assertEquals(CompareDestination("3", "4"), current()) }
    }

    @Test
    fun `the same link twice does not stack a second compare screen`() {
        start()
        composeRule.runOnIdle {
            navController.navigateToCompare("1", "2")
            navController.navigateToCompare("1", "2")
        }
        composeRule.runOnIdle {
            val screens = navController.currentBackStack.value.filter { it.destination.hasRoute<CompareDestination>() }
            assertEquals(1, screens.size)
        }
    }
}
