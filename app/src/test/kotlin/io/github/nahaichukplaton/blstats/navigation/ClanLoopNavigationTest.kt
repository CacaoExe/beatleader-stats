package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import io.github.nahaichukplaton.blstats.feature.clans.navigation.navigateToClan
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.profile.navigation.navigateToProfile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClanLoopNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun start() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeDestination) {
                composable<HomeDestination> {}
                composable<ClanDestination> {}
                composable<ProfileDestination> {}
            }
        }
    }

    private fun stack(): List<Any> = navController.currentBackStack.value.mapNotNull {
        when {
            it.destination.hasRoute<ClanDestination>() -> it.toRoute<ClanDestination>()
            it.destination.hasRoute<ProfileDestination>() -> it.toRoute<ProfileDestination>()
            else -> null
        }
    }

    @Test
    fun `clan to profile and back to the same clan keeps one clan entry`() {
        start()
        composeRule.runOnIdle { navController.navigateToClan("UKR") }
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { navController.navigateToClan("UKR") }
        composeRule.runOnIdle {
            assertEquals(listOf<Any>(ClanDestination("UKR")), stack())
            assertEquals(ClanDestination("UKR"), navController.currentBackStackEntry?.toRoute<ClanDestination>())
        }
    }

    @Test
    fun `profile to clan and back to the same profile keeps one profile entry`() {
        start()
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { navController.navigateToClan("UKR") }
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { assertEquals(listOf<Any>(ProfileDestination("X")), stack()) }
    }

    @Test
    fun `another clan or player still stacks`() {
        start()
        composeRule.runOnIdle { navController.navigateToClan("UKR") }
        composeRule.runOnIdle { navController.navigateToProfile("X") }
        composeRule.runOnIdle { navController.navigateToClan("CATT") }
        composeRule.runOnIdle {
            assertEquals(
                listOf<Any>(ClanDestination("UKR"), ProfileDestination("X"), ClanDestination("CATT")),
                stack(),
            )
        }
    }
}
