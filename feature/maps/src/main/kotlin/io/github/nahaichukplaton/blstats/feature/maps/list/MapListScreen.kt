package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.nahaichukplaton.blstats.core.model.BeatMap

/** Список карт раздела. */
@Suppress("UnusedParameter") // Заглушка.
@Composable
internal fun MapListRoute(onOpenMap: (BeatMap) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize())
}
