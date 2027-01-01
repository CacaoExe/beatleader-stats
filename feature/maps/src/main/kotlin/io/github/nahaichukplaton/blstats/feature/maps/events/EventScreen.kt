package io.github.nahaichukplaton.blstats.feature.maps.events

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRow
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRowSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHold
import io.github.nahaichukplaton.blstats.feature.maps.component.pagedRows
import io.github.nahaichukplaton.blstats.feature.maps.component.rememberRetryHold
import io.github.nahaichukplaton.blstats.feature.maps.component.toDataError
import io.github.nahaichukplaton.blstats.feature.maps.description.openExternalLink
import kotlinx.coroutines.flow.flowOf

/**
 * Страница события.
 *
 * @param onOpenMap открыть страницу этой карты.
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 */
@Composable
internal fun EventRoute(
    onOpenMap: (BeatMap) -> Unit,
    onOpenPlayer: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EventViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(EventEvent.Started)
        onStopOrDispose {}
    }
    // Собирается только список открытой вкладки: вторая не запрашивает сеть, пока на неё не перешли.
    val participants = if (state.tab == EventTab.Players) viewModel.participants else null
    val maps = if (state.tab == EventTab.Maps) viewModel.maps else null
    EventScreen(
        state = state,
        participants = participants?.collectAsLazyPagingItems(),
        maps = maps?.collectAsLazyPagingItems(),
        onEvent = { event ->
            when (event) {
                is EventEvent.OpenPlayer -> onOpenPlayer(event.playerId)
                is EventEvent.OpenMap -> onOpenMap(event.map)
                is EventEvent.OpenLink -> if (!context.openExternalLink(event.url)) {
                    Toast.makeText(context, R.string.maps_link_open_failed, Toast.LENGTH_SHORT).show()
                }
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

/**
 * @param participants участники; нужны только на вкладке [EventTab.Players], на другой `null`.
 * @param maps карты; нужны только на вкладке [EventTab.Maps]. Там `null` значит, что плейлиста с картами у события нет.
 */
@Composable
internal fun EventScreen(
    state: EventUiState,
    participants: LazyPagingItems<EventParticipant>?,
    maps: LazyPagingItems<BeatMap>?,
    onEvent: (EventEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryHold = rememberRetryHold(participants ?: maps)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header", contentType = "header") {
            EventHeader(state = state, onOpenLink = { onEvent(EventEvent.OpenLink(it)) })
        }
        item(key = "tabs", contentType = "tabs") {
            Tabs(selected = state.tab, onSelect = { onEvent(EventEvent.TabSelected(it)) })
        }
        when (state.tab) {
            EventTab.Players -> if (participants != null) {
                participantRows(participants, state.scoreUnit, retryHold, onEvent)
            }
            EventTab.Maps -> mapRows(maps, retryHold, onEvent)
        }
    }
}

@Composable
private fun Tabs(selected: EventTab, onSelect: (EventTab) -> Unit) {
    BlStatsSegmentedSwitch(
        options = EventTab.entries,
        selected = selected,
        label = {
            stringResource(
                when (it) {
                    EventTab.Players -> R.string.event_tab_players
                    EventTab.Maps -> R.string.event_tab_maps
                },
            )
        },
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun LazyListScope.participantRows(
    participants: LazyPagingItems<EventParticipant>,
    scoreUnit: EventScoreUnit,
    retryHold: RetryHold,
    onEvent: (EventEvent) -> Unit,
) {
    pagedRows(
        items = participants,
        prefix = "players",
        key = { it.id },
        retryHold = retryHold,
        emptyTitle = { stringResource(R.string.event_players_empty_title) },
        emptyDescription = { stringResource(R.string.event_players_empty_description) },
        skeleton = { shimmer -> ParticipantRowSkeleton(shimmer) },
        row = { player ->
            ParticipantRow(
                participant = player,
                scoreUnit = scoreUnit,
                onClick = { onEvent(EventEvent.OpenPlayer(player.id)) },
            )
        },
    )
    loadingRoom(participants, retryHold, prefix = "players")
}

private fun LazyListScope.mapRows(
    maps: LazyPagingItems<BeatMap>?,
    retryHold: RetryHold,
    onEvent: (EventEvent) -> Unit,
) {
    // Повтор не вернёт карты, которых у сервера нет, поэтому здесь не ошибка с Retry, а пояснение.
    if (maps == null || (maps.isMissing() && !retryHold.isActive)) {
        item(key = "maps-unavailable", contentType = "empty") {
            EmptyState(
                title = stringResource(R.string.event_maps_unavailable_title),
                description = stringResource(R.string.event_maps_unavailable_description),
            )
        }
        return
    }
    pagedRows(
        items = maps,
        prefix = "maps",
        key = { it.id },
        retryHold = retryHold,
        emptyTitle = { stringResource(R.string.maps_empty_title) },
        emptyDescription = { stringResource(R.string.maps_empty_description) },
        skeleton = { shimmer -> MapRowSkeleton(shimmer) },
        row = { map -> MapRow(map = map, onClick = { onEvent(EventEvent.OpenMap(map)) }) },
    )
    loadingRoom(maps, retryHold, prefix = "maps")
}

/** Сервер не нашёл плейлист события: так бывает у старых. */
private fun LazyPagingItems<*>.isMissing(): Boolean {
    val refresh = loadState.refresh
    return itemCount == 0 && refresh is LoadState.Error && refresh.error.toDataError() == DataError.NotFound
}

/**
 * Пустое место под заглушками первой загрузки. Они короче экрана: без него при смене вкладки список подтянулся бы
 * вверх, к шапке события.
 */
private fun LazyListScope.loadingRoom(items: LazyPagingItems<*>, retryHold: RetryHold, prefix: String) {
    val isFirstLoad = items.itemCount == 0 && items.loadState.refresh is LoadState.Loading
    if (isFirstLoad || retryHold.isActive) {
        item(key = "$prefix-loading-room", contentType = "loading-room") {
            Spacer(modifier = Modifier.fillParentMaxHeight())
        }
    }
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun EventScreenPreview() {
    val event = PreviewEvents.events.first()
    BlStatsTheme {
        BlStatsBackground {
            EventScreen(
                state = EventUiState(
                    name = event.name,
                    now = PreviewEvents.now,
                    endsAt = event.endsAt,
                    description = event.description,
                ),
                participants = flowOf(PagingData.from(PreviewEvents.participants)).collectAsLazyPagingItems(),
                maps = null,
                onEvent = {},
            )
        }
    }
}
