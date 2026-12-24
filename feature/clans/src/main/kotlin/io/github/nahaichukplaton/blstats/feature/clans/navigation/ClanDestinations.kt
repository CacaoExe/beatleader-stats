package io.github.nahaichukplaton.blstats.feature.clans.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.clans.clan.ClanRoute
import io.github.nahaichukplaton.blstats.feature.clans.globalmap.GlobalMapRoute
import io.github.nahaichukplaton.blstats.feature.clans.ranking.ClanRankingRoute
import kotlinx.serialization.Serializable

/** Рейтинг кланов. */
@Serializable
data object ClanRankingDestination

/** Экран клана. [tag] — тег клана BeatLeader (`UKR`), по нему клан открывается и из профиля игрока. */
@Serializable
data class ClanDestination(val tag: String) {
    companion object {
        /** Имя аргумента в `SavedStateHandle`; совпадает с именем свойства. */
        const val ARG_TAG = "tag"
    }
}

/** Карта захватов: все рейтинговые карты и кланы, которые их держат. */
@Serializable
data object GlobalMapDestination

/** Повторное нажатие, пока рейтинг уже наверху стека, ничего не открывает. */
fun NavController.navigateToClanRanking(navOptions: NavOptions? = null) {
    if (currentBackStackEntry?.destination?.hasRoute<ClanRankingDestination>() == true) return
    navigate(ClanRankingDestination, navOptions)
}

/** Повторное нажатие, пока карта уже наверху стека, ничего не открывает. */
fun NavController.navigateToGlobalMap(navOptions: NavOptions? = null) {
    if (currentBackStackEntry?.destination?.hasRoute<GlobalMapDestination>() == true) return
    navigate(GlobalMapDestination, navOptions)
}

/** Тот же клан наверху стека не открывается повторно, а уже лежащий глубже — выносится наверх возвратом к нему. */
fun NavController.navigateToClan(tag: String, navOptions: NavOptions? = null) {
    val route = ClanDestination(tag)
    val top = currentBackStackEntry
    val isSame = top?.destination?.hasRoute<ClanDestination>() == true && top.toRoute<ClanDestination>() == route
    if (isSame) return
    // Цикл клан -> профиль -> тот же клан не растит стек: возвращаемся к уже открытому экрану.
    if (popBackStack(route, inclusive = false)) return
    navigate(route, navOptions)
}

/**
 * Добавляет экраны кланов в граф навигации.
 *
 * @param onOpenClan открыть клан с этим тегом.
 * @param onOpenGlobalMap открыть карту захватов.
 * @param onFindPlayer открыть лидерборд, чтобы найти и закрепить свой профиль.
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 * @param onOpenMapLeaderboard открыть лидерборд карты с этим ID.
 */
fun NavGraphBuilder.clanScreens(
    onOpenClan: (tag: String) -> Unit,
    onOpenGlobalMap: () -> Unit,
    onFindPlayer: () -> Unit,
    onOpenPlayer: (playerId: String) -> Unit,
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
) {
    composable<ClanRankingDestination> {
        ClanRankingRoute(onOpenClan = onOpenClan, onOpenGlobalMap = onOpenGlobalMap, onFindPlayer = onFindPlayer)
    }
    composable<GlobalMapDestination> {
        GlobalMapRoute(onOpenMapLeaderboard = onOpenMapLeaderboard, onOpenClan = onOpenClan)
    }
    composable<ClanDestination> {
        ClanRoute(onOpenPlayer = onOpenPlayer, onOpenMapLeaderboard = onOpenMapLeaderboard)
    }
}
