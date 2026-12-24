package io.github.nahaichukplaton.blstats.feature.scores.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.scores.board.MapLeaderboardRoute
import kotlinx.serialization.Serializable

/** Лидерборд карты. [leaderboardId] — ID лидерборда BeatLeader (`b72491`), он же `Score.leaderboardId`. */
@Serializable
data class MapLeaderboardDestination(val leaderboardId: String) {
    companion object {
        /** Имя аргумента в `SavedStateHandle`; совпадает с именем свойства. */
        const val ARG_LEADERBOARD_ID = "leaderboardId"
    }
}

/**
 * Повторное нажатие, пока этот же лидерборд уже наверху стека, ничего не открывает. Если он лежит сразу под текущим
 * экраном (лидерборд -> скор -> тот же лидерборд), возвращаемся на него, чтобы цикл не растил стек. Лидерборд глубже
 * в стеке открывается заново: возврат к нему снял бы экраны между ними.
 */
fun NavController.navigateToMapLeaderboard(leaderboardId: String, navOptions: NavOptions? = null) {
    val route = MapLeaderboardDestination(leaderboardId)
    when {
        currentBackStackEntry.shows(route) -> Unit
        previousBackStackEntry.shows(route) -> popBackStack()
        else -> navigate(route, navOptions)
    }
}

private fun NavBackStackEntry?.shows(route: MapLeaderboardDestination): Boolean =
    this?.destination?.hasRoute<MapLeaderboardDestination>() == true && toRoute<MapLeaderboardDestination>() == route

/**
 * Добавляет экран лидерборда карты в граф навигации.
 *
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 * @param onOpenScore открыть детали скора с этим ID.
 */
fun NavGraphBuilder.mapLeaderboardScreen(
    onOpenPlayer: (playerId: String) -> Unit,
    onOpenScore: (scoreId: Long) -> Unit,
) {
    composable<MapLeaderboardDestination> {
        MapLeaderboardRoute(onOpenPlayer = onOpenPlayer, onOpenScore = onOpenScore)
    }
}
