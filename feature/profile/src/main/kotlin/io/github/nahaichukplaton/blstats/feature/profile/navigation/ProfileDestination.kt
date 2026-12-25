package io.github.nahaichukplaton.blstats.feature.profile.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.profile.ProfileRoute
import io.github.nahaichukplaton.blstats.feature.profile.ProfileSection
import kotlinx.serialization.Serializable

/** Экран профиля игрока. [playerId] — ID BeatLeader (Steam ID или короткий Oculus ID). */
@Serializable
data class ProfileDestination(val playerId: String) {
    companion object {
        /** Имя аргумента в `SavedStateHandle`; совпадает с именем свойства. */
        const val ARG_PLAYER_ID = "playerId"
    }
}

/** Тот же профиль наверху стека не открывается повторно, а уже лежащий глубже — выносится наверх возвратом к нему. */
fun NavController.navigateToProfile(playerId: String, navOptions: NavOptions? = null) {
    val route = ProfileDestination(playerId)
    val top = currentBackStackEntry
    val isSame = top?.destination?.hasRoute<ProfileDestination>() == true && top.toRoute<ProfileDestination>() == route
    if (isSame) return
    // Цикл профиль -> клан -> тот же профиль не растит стек: возвращаемся к уже открытому экрану.
    if (popBackStack(route, inclusive = false)) return
    navigate(route, navOptions)
}

/**
 * Добавляет экран профиля в граф навигации.
 *
 * @param onOpenClan открыть клан с этим тегом.
 * @param onCompare открыть сравнение: мой закреплённый игрок и игрок этого профиля.
 * @param scoresSection собирает список скоров под статистикой. Вызывается внутри destination,
 * поэтому её ViewModel получает аргументы этого экрана.
 */
fun NavGraphBuilder.profileScreen(
    onOpenClan: (tag: String) -> Unit,
    onCompare: (myPlayerId: String, playerId: String) -> Unit,
    scoresSection: @Composable () -> ProfileSection,
) {
    composable<ProfileDestination> {
        ProfileRoute(onOpenClan = onOpenClan, onCompare = onCompare, scoresSection = scoresSection)
    }
}
