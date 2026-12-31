package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.nahaichukplaton.blstats.core.model.BeatMap

/**
 * Заглушка: экран Playlists ещё не сделан.
 *
 * @param onOpenMap открыть страницу этой карты.
 */
@Suppress("UnusedParameter") // Заглушка.
@Composable
internal fun PlaylistsRoute(
    onOpenMap: (BeatMap) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize())
}
