package io.github.nahaichukplaton.blstats.feature.maps.playlists

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRow
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRowSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.component.PreviewMaps
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHold
import io.github.nahaichukplaton.blstats.feature.maps.component.SizedPlaceholder
import io.github.nahaichukplaton.blstats.feature.maps.component.indexedPagedRows
import io.github.nahaichukplaton.blstats.feature.maps.component.rememberRetryHold
import io.github.nahaichukplaton.blstats.feature.maps.component.toDataError
import io.github.nahaichukplaton.blstats.feature.maps.description.DescriptionText
import io.github.nahaichukplaton.blstats.feature.maps.description.openExternalLink
import io.github.nahaichukplaton.blstats.feature.maps.map.StackedFontScale
import kotlinx.coroutines.flow.flowOf

private val HeaderCoverSize = 112.dp

/** По этому числу карт заглушка узнаёт свой размер. */
private const val TypicalMapCount = 25

/**
 * Страница плейлиста: описание и карты.
 *
 * @param onOpenMap открыть страницу этой карты.
 */
@Composable
internal fun PlaylistRoute(
    onOpenMap: (BeatMap) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    PlaylistScreen(
        state = state,
        maps = viewModel.maps.collectAsLazyPagingItems(),
        onEvent = { event ->
            when (event) {
                is PlaylistEvent.OpenMap -> onOpenMap(event.map)
                is PlaylistEvent.OpenLink -> if (!context.openExternalLink(event.url)) {
                    Toast.makeText(context, R.string.maps_link_open_failed, Toast.LENGTH_SHORT).show()
                }
                PlaylistEvent.Retry -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun PlaylistScreen(
    state: PlaylistUiState,
    maps: LazyPagingItems<BeatMap>,
    onEvent: (PlaylistEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryHold = rememberRetryHold(maps)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header", contentType = "header") {
            Column(
                modifier = Modifier.padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header(state.header, state.mapCount.orLoaded(maps))
                if (state.header.description.isNotEmpty()) {
                    DescriptionText(
                        description = state.header.description,
                        onOpenLink = { onEvent(PlaylistEvent.OpenLink(it)) },
                    )
                }
            }
        }
        if (maps.isNotFound() && !retryHold.isActive) {
            // Повтор здесь не поможет: сервер ответил, что такого плейлиста нет.
            item(key = "not-found", contentType = "empty") {
                EmptyState(
                    title = stringResource(R.string.playlist_not_found_title),
                    description = stringResource(R.string.playlist_not_found_description),
                )
            }
        } else {
            mapRows(maps, retryHold, onEvent)
        }
    }
}

private fun LazyListScope.mapRows(
    maps: LazyPagingItems<BeatMap>,
    retryHold: RetryHold,
    onEvent: (PlaylistEvent) -> Unit,
) {
    indexedPagedRows(
        items = maps,
        prefix = "maps",
        key = { it.id },
        retryHold = retryHold,
        emptyTitle = { stringResource(R.string.maps_empty_title) },
        emptyDescription = { stringResource(R.string.playlist_empty_description) },
        skeleton = { shimmer -> MapRowSkeleton(shimmer) },
        onRetry = {
            maps.retry()
            onEvent(PlaylistEvent.Retry)
        },
        row = { _, map -> MapRow(map = map, onClick = { onEvent(PlaylistEvent.OpenMap(map)) }) },
    )
}

/** Если число узнать не удалось, а список загружен до конца, его длина и есть это число. */
private fun PlaylistMapCount.orLoaded(maps: LazyPagingItems<BeatMap>): PlaylistMapCount {
    val isComplete = maps.loadState.refresh is LoadState.NotLoading && maps.loadState.append.endOfPaginationReached
    return if (this == PlaylistMapCount.Unknown && isComplete) PlaylistMapCount.Loaded(maps.itemCount) else this
}

private fun LazyPagingItems<BeatMap>.isNotFound(): Boolean {
    val refresh = loadState.refresh
    return itemCount == 0 && refresh is LoadState.Error && refresh.error.toDataError() == DataError.NotFound
}

@Composable
private fun Header(header: PlaylistHeader, mapCount: PlaylistMapCount) {
    val cover: @Composable () -> Unit = {
        MapCover(coverUrl = header.coverUrl, mapName = header.title, size = HeaderCoverSize, decorative = true)
    }
    if (LocalDensity.current.fontScale >= StackedFontScale) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            cover()
            HeaderText(header, mapCount)
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cover()
            HeaderText(header, mapCount, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeaderText(header: PlaylistHeader, mapCount: PlaylistMapCount, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = header.title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (header.owner.isNotBlank()) {
            Text(
                text = stringResource(R.string.playlist_owner, header.owner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (mapCount) {
            PlaylistMapCount.Loading ->
                SizedPlaceholder(shimmer = rememberShimmer(), inset = 2.dp) { MapCount(TypicalMapCount) }
            is PlaylistMapCount.Loaded -> MapCount(mapCount.value)
            PlaylistMapCount.Unknown -> Unit
        }
    }
}

@Composable
private fun MapCount(count: Int) {
    Text(
        text = mapCountText(count),
        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun PlaylistScreenPreview() {
    val playlist = PreviewPlaylists.first()
    BlStatsTheme {
        BlStatsBackground {
            PlaylistScreen(
                state = PlaylistUiState(
                    header = PlaylistHeader(playlist.title, playlist.owner, playlist.description, coverUrl = null),
                    mapCount = PlaylistMapCount.Loaded(2),
                ),
                maps = flowOf(PagingData.from(listOf(PreviewMaps.ranked, PreviewMaps.unranked)))
                    .collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}
