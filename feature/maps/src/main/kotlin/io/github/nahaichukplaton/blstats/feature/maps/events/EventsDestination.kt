package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMap
import kotlinx.serialization.Serializable

/** События BeatLeader. */
@Serializable
data object EventsDestination

/** Повторное нажатие, пока экран уже наверху стека, ничего не открывает. */
fun NavController.navigateToEvents() {
    if (currentBackStackEntry?.destination?.hasRoute<EventsDestination>() == true) return
    navigate(EventsDestination)
}

/**
 * Экраны Events; подключаются в `mapsScreens`.
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 */
internal fun NavGraphBuilder.eventsScreens(
    navController: NavController,
    onOpenPlayer: (playerId: String) -> Unit,
) {
    composable<EventsDestination> {
        EventsRoute(
            onOpenMap = { map -> navController.navigateToMap(map) },
            onOpenPlayer = onOpenPlayer,
        )
    }
}
