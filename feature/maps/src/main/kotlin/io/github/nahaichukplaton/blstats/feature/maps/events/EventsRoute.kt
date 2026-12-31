package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.nahaichukplaton.blstats.core.model.BeatMap

/**
 * Заглушка: экран Events ещё не сделан.
 *
 * @param onOpenMap открыть страницу этой карты.
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 */
@Suppress("UnusedParameter") // Заглушка.
@Composable
internal fun EventsRoute(
    onOpenMap: (BeatMap) -> Unit,
    onOpenPlayer: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize())
}
