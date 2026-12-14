package io.github.nahaichukplaton.blstats.feature.highlights.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.highlights.HighlightRoute
import kotlinx.serialization.Serializable

/**
 * Хайлайт скора: реплей с точки превью карты.
 *
 * @property scoreId ID скора BeatLeader, чей реплей показываем.
 * @property mapHash hash карты этого скора.
 */
@Serializable
data class HighlightDestination(val scoreId: Long, val mapHash: String) {
    companion object {
        /** Имена аргументов в `SavedStateHandle`; совпадают с именами свойств. */
        const val ARG_SCORE_ID = "scoreId"
        const val ARG_MAP_HASH = "mapHash"
    }
}

/** Повторное нажатие, пока этот же экран с теми же аргументами уже наверху стека, ничего не открывает. */
fun NavController.navigateToHighlight(scoreId: Long, mapHash: String, navOptions: NavOptions? = null) {
    val route = HighlightDestination(scoreId, mapHash)
    val top = currentBackStackEntry
    val isSame = top?.destination?.hasRoute<HighlightDestination>() == true &&
        top.toRoute<HighlightDestination>() == route
    if (isSame) return
    navigate(route, navOptions)
}

/** Добавляет экран хайлайта в граф навигации. */
fun NavGraphBuilder.highlightScreen() {
    composable<HighlightDestination> {
        HighlightRoute()
    }
}
