package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.model.BeatMap

/**
 * Подборки Trending.
 *
 * @param onOpenMap открыть страницу этой карты.
 */
@Composable
internal fun TrendingRoute(
    onOpenMap: (BeatMap) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrendingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrendingScreen(
        state = state,
        onEvent = { event ->
            if (event is TrendingEvent.OpenMap) onOpenMap(event.map) else viewModel.onEvent(event)
        },
        modifier = modifier,
    )
}
