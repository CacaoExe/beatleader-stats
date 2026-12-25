package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.notifications.NotificationsDestination
import io.github.nahaichukplaton.blstats.feature.notifications.navigateToNotifications
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.reflect.KClass

/**
 * Переходы кнопок пустых экранов: «Find a player» и «Open settings». Проверяются функции перехода; какую из них зовёт
 * кнопка, задаёт `BlStatsApp`, и без Hilt это здесь не проверить.
 */
@RunWith(RobolectricTestRunner::class)
class EmptyScreenNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private fun start() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeDestination) {
                composable<HomeDestination> {}
                composable<FollowsDestination> {}
                composable<FollowedActivityDestination> {}
                composable<LeaderboardDestination> {}
                composable<NotificationsDestination> {}
                composable<SettingsDestination> {}
            }
        }
    }

    private fun assertShown(route: KClass<*>) = composeRule.runOnIdle {
        val shown = navController.currentBackStackEntry?.destination
        assertTrue("$shown is not ${route.simpleName}", shown?.hasRoute(route) == true)
    }

    /** Двойное нажатие открывает один экран, и одно «Назад» возвращает на [origin]. */
    private fun assertOpensAndReturns(origin: KClass<*>, target: KClass<*>, open: NavController.() -> Unit) {
        assertShown(origin)
        composeRule.runOnIdle {
            navController.open()
            navController.open()
        }
        assertShown(target)
        composeRule.runOnIdle { navController.popBackStack() }
        assertShown(origin)
    }

    @Test
    fun `find a player opens the leaderboard from home and back`() {
        start()

        assertOpensAndReturns(HomeDestination::class, LeaderboardDestination::class) { openLeaderboard() }
    }

    @Test
    fun `find a player opens the leaderboard from follows and back`() {
        start()
        composeRule.runOnIdle { navController.navigate(FollowsDestination) }

        assertOpensAndReturns(FollowsDestination::class, LeaderboardDestination::class) { openLeaderboard() }
    }

    @Test
    fun `find a player opens the leaderboard from followed activity and back`() {
        start()
        composeRule.runOnIdle { navController.navigate(FollowedActivityDestination) }

        assertOpensAndReturns(FollowedActivityDestination::class, LeaderboardDestination::class) { openLeaderboard() }
    }

    @Test
    fun `find a player opens the leaderboard from notifications and back`() {
        start()
        composeRule.runOnIdle { navController.navigateToNotifications() }

        assertOpensAndReturns(NotificationsDestination::class, LeaderboardDestination::class) { openLeaderboard() }
    }

    @Test
    fun `find a player shows all players and not the follows`() {
        start()
        composeRule.runOnIdle { navController.openLeaderboard() }

        composeRule.runOnIdle {
            val shown = navController.currentBackStackEntry?.toRoute<LeaderboardDestination>()
            assertEquals(LeaderboardDestination(showFollowing = false), shown)
        }
    }

    @Test
    fun `open settings opens the settings from notifications and back`() {
        start()
        composeRule.runOnIdle { navController.navigateToNotifications() }

        assertOpensAndReturns(NotificationsDestination::class, SettingsDestination::class) { openSettings() }
    }
}
