package io.github.nahaichukplaton.blstats.feature.scores.navigation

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

/** Повторное нажатие, пока этот же лидерборд уже наверху стека, ничего не открывает. */
fun NavController.navigateToMapLeaderboard(leaderboardId: String, navOptions: NavOptions? = null) {
    val route = MapLeaderboardDestination(leaderboardId)
    val top = currentBackStackEntry
    val isSame = top?.destination?.hasRoute<MapLeaderboardDestination>() == true &&
        top.toRoute<MapLeaderboardDestination>() == route
    if (isSame) return
    navigate(route, navOptions)
}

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
