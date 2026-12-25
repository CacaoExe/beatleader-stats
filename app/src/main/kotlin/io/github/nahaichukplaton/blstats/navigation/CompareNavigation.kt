package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.feature.compare.CompareRoute
import io.github.nahaichukplaton.blstats.feature.compare.CompareSlot
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.navigateToHighlight
import io.github.nahaichukplaton.blstats.feature.profile.navigation.navigateToProfile
import io.github.nahaichukplaton.blstats.feature.search.SearchRoute

/** Ключ, под которым экран выбора оставляет ID игрока экрану сравнения. */
private fun pickedPlayerKey(slot: String) = "picked_player_$slot"

/**
 * Экран «Сравнение» и экран выбора игрока для него.
 *
 * Выбранный игрок передаётся назад через `savedStateHandle` записи экрана сравнения в стеке
 * навигации — так модули сравнения и поиска не знают друг о друге.
 */
fun NavGraphBuilder.compareScreens(navController: NavController) {
    composable<CompareDestination> { entry ->
        val handle = entry.savedStateHandle
        val pickedA by handle.getStateFlow<String?>(pickedPlayerKey(CompareSlot.A.name), null)
            .collectAsStateWithLifecycle()
        val pickedB by handle.getStateFlow<String?>(pickedPlayerKey(CompareSlot.B.name), null)
            .collectAsStateWithLifecycle()

        CompareRoute(
            initialPair = entry.toRoute<CompareDestination>().pair,
            pickedPlayers = buildMap {
                pickedA?.let { put(CompareSlot.A, it) }
                pickedB?.let { put(CompareSlot.B, it) }
            },
            onPickedPlayerConsumed = { slot -> handle.set<String?>(pickedPlayerKey(slot.name), null) },
            onPickPlayer = { slot ->
                navController.navigate(ComparePickDestination(slot.name)) { launchSingleTop = true }
            },
            onOpenHighlight = { scoreId, mapHash -> navController.navigateToHighlight(scoreId, mapHash) },
            onOpenProfile = { playerId -> navController.navigateToProfile(playerId) },
        )
    }
    composable<ComparePickDestination> { entry ->
        val slot = entry.toRoute<ComparePickDestination>().slot
        SearchRoute(
            onPlayerClick = { playerId -> navController.finishPlayerPick(slot, playerId) },
        )
    }
}

/**
 * Возвращает выбранного игрока на экран сравнения. Повторное нажатие, пока экран выбора уже закрывается,
 * ничего не делает: иначе оно закрыло бы и «Сравнение».
 */
internal fun NavController.finishPlayerPick(slot: String, playerId: String) {
    if (currentDestination?.hasRoute<ComparePickDestination>() != true) return
    previousBackStackEntry?.savedStateHandle?.set(pickedPlayerKey(slot), playerId)
    popBackStack()
}

/**
 * Открывает временное сравнение пары [playerAId] и [playerBId] (виджет или «Compare with me» в чужом профиле).
 *
 * Каждый раз это новая запись стека: экран берёт пару из маршрута один раз, и смена аргументов открытой записи
 * (`launchSingleTop`) оставила бы на нём прежнюю пару. Временное сравнение на экране заменяется, чтобы стек не рос,
 * а обычное остаётся под новым со своим выбором.
 */
fun NavController.navigateToCompare(playerAId: String, playerBId: String) {
    val top = currentBackStackEntry
    val replacesTop = top?.destination?.hasRoute<CompareDestination>() == true &&
        top.toRoute<CompareDestination>().pair != null
    navigate(CompareDestination(playerAId, playerBId)) {
        // Снимается только верхняя запись: обычное сравнение под временным не трогаем.
        if (replacesTop) popUpTo<CompareDestination> { inclusive = true }
    }
}
