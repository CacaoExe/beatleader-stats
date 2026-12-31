package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.pagedRows
import io.github.nahaichukplaton.blstats.feature.maps.component.rememberRetryHold
import kotlinx.coroutines.flow.flowOf

/**
 * Список событий, новые первыми.
 *
 * @param onOpenEvent открыть страницу этого события.
 */
@Composable
internal fun EventsRoute(
    onOpenEvent: (BeatLeaderEvent) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EventsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(EventsEvent.Started)
        onStopOrDispose {}
    }
    EventsScreen(
        state = state,
        events = viewModel.events.collectAsLazyPagingItems(),
        onEvent = { event ->
            if (event is EventsEvent.OpenEvent) onOpenEvent(event.event) else viewModel.onEvent(event)
        },
        modifier = modifier,
    )
}

@Composable
internal fun EventsScreen(
    state: EventsUiState,
    events: LazyPagingItems<BeatLeaderEvent>,
    onEvent: (EventsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryHold = rememberRetryHold(events)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        pagedRows(
            items = events,
            prefix = "events",
            key = { it.id },
            retryHold = retryHold,
            emptyTitle = { stringResource(R.string.events_empty_title) },
            emptyDescription = { stringResource(R.string.events_empty_description) },
            skeleton = { shimmer -> EventRowSkeleton(shimmer) },
            row = { event ->
                EventRow(event = event, now = state.now, onClick = { onEvent(EventsEvent.OpenEvent(event)) })
            },
        )
    }
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun EventsScreenPreview() {
    BlStatsTheme {
        BlStatsBackground {
            EventsScreen(
                state = EventsUiState(now = PreviewEvents.now),
                events = flowOf(PagingData.from(PreviewEvents.events)).collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}
