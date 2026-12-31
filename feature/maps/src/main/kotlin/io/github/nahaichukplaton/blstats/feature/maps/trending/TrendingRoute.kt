package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.nahaichukplaton.blstats.core.model.BeatMap

/**
 * Заглушка: экран Trending ещё не сделан.
 *
 * @param onOpenMap открыть страницу этой карты.
 */
@Suppress("UnusedParameter") // Заглушка.
@Composable
internal fun TrendingRoute(
    onOpenMap: (BeatMap) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize())
}
