package io.github.nahaichukplaton.blstats.feature.scores.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreDetailsRoute
import kotlinx.serialization.Serializable

/** Детали одного скора. [scoreId] — ID скора BeatLeader. */
@Serializable
data class ScoreDetailsDestination(val scoreId: Long) {
    companion object {
        /** Имя аргумента в `SavedStateHandle`; совпадает с именем свойства. */
        const val ARG_SCORE_ID = "scoreId"
    }
}

/** Повторное нажатие, пока этот же экран с теми же аргументами уже наверху стека, ничего не открывает. */
fun NavController.navigateToScoreDetails(scoreId: Long, navOptions: NavOptions? = null) {
    val route = ScoreDetailsDestination(scoreId)
    val top = currentBackStackEntry
    val isSame = top?.destination?.hasRoute<ScoreDetailsDestination>() == true &&
        top.toRoute<ScoreDetailsDestination>() == route
    if (isSame) return
    navigate(route, navOptions)
}

/**
 * Добавляет экран деталей скора в граф навигации.
 *
 * @param onOpenHighlight нажата кнопка «Хайлайт»; аргументы — ID скора и hash его карты.
 * @param onOpenMapLeaderboard нажата кнопка «Map Leaderboard»; аргумент — ID лидерборда.
 * @param onOpenPlayer нажата строка игрока; аргумент — ID автора скора.
 */
fun NavGraphBuilder.scoreDetailsScreen(
    onOpenHighlight: (scoreId: Long, mapHash: String) -> Unit,
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
    onOpenPlayer: (playerId: String) -> Unit,
) {
    composable<ScoreDetailsDestination> {
        ScoreDetailsRoute(
            onOpenHighlight = onOpenHighlight,
            onOpenMapLeaderboard = onOpenMapLeaderboard,
            onOpenPlayer = onOpenPlayer,
        )
    }
}
