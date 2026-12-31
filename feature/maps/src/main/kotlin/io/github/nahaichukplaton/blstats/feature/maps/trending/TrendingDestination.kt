package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMap
import kotlinx.serialization.Serializable

/** Подборки Trending. */
@Serializable
data object TrendingDestination

/** Повторное нажатие, пока экран уже наверху стека, ничего не открывает. */
fun NavController.navigateToTrending() {
    if (currentBackStackEntry?.destination?.hasRoute<TrendingDestination>() == true) return
    navigate(TrendingDestination)
}

/**
 * Экраны Trending; подключаются в `mapsScreens`.
 */
internal fun NavGraphBuilder.trendingScreens(navController: NavController) {
    composable<TrendingDestination> {
        TrendingRoute(onOpenMap = { map -> navController.navigateToMap(map) })
    }
}
