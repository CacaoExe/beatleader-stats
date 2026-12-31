package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.nahaichukplaton.blstats.core.model.MapListSection

/** Первый экран раздела «Maps». */
@Suppress("UnusedParameter") // Заглушка.
@Composable
internal fun MapsRoute(
    onOpenSection: (MapListSection) -> Unit,
    onOpenTrending: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenPlaylists: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize())
}
