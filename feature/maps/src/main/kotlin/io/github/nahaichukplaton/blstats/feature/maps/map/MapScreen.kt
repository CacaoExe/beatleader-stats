package io.github.nahaichukplaton.blstats.feature.maps.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSectionHeader
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.PreviewMaps

private val HeaderCoverSize = 112.dp
private const val SkeletonCount = 4

/** С этого масштаба шрифта текст стоит под обложкой, а длина, BPM и дата — друг под другом. */
internal const val StackedFontScale = 1.5f

/**
 * Страница карты.
 *
 * @param onOpenMapLeaderboard открыть лидерборд карты с этим ID.
 */
@Composable
fun MapRoute(
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MapScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is MapEvent.OpenLeaderboard -> onOpenMapLeaderboard(event.leaderboardId)
                MapEvent.Retry -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun MapScreen(state: MapUiState, onEvent: (MapEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Header(state.header)
        when (val content = state.content) {
            MapContent.Loading -> {
                SkeletonList(count = 1, contentDescription = stringResource(R.string.maps_loading)) { shimmer ->
                    MapFactsSkeleton(shimmer)
                }
                BlStatsSectionHeader(stringResource(R.string.map_leaderboards), Modifier.padding(top = 12.dp))
                SkeletonList(count = SkeletonCount, modifier = Modifier.clearAndSetSemantics {}) { shimmer ->
                    LeaderboardRowSkeleton(shimmer)
                }
            }
            is MapContent.Failed -> ErrorState(error = content.error, onRetry = { onEvent(MapEvent.Retry) })
            is MapContent.Loaded -> {
                MapFacts(content.map)
                Leaderboards(content.map, onOpen = { onEvent(MapEvent.OpenLeaderboard(it)) })
            }
        }
    }
}

@Composable
private fun Header(header: MapHeader) {
    val cover: @Composable () -> Unit = {
        MapCover(coverUrl = header.coverUrl, mapName = header.name, size = HeaderCoverSize, decorative = true)
    }
    if (LocalDensity.current.fontScale >= StackedFontScale) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            cover()
            HeaderText(header)
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cover()
            HeaderText(header, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeaderText(header: MapHeader, modifier: Modifier = Modifier) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = header.name,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (header.author.isNotBlank()) {
            Text(text = header.author, style = MaterialTheme.typography.bodyMedium, color = secondary)
        }
        if (header.mapper.isNotBlank()) {
            Text(
                text = stringResource(R.string.map_mapped_by, header.mapper),
                style = MaterialTheme.typography.bodyMedium,
                color = secondary,
            )
        }
    }
}

@Composable
private fun Leaderboards(map: BeatMap, onOpen: (leaderboardId: String) -> Unit) {
    val standard = map.standardDifficulties()
    val other = map.otherDifficulties()
    if (standard.isNotEmpty()) {
        BlStatsSectionHeader(stringResource(R.string.map_leaderboards), Modifier.padding(top = 12.dp))
        standard.forEach { LeaderboardRow(it, onClick = { onOpen(it.leaderboardId) }) }
    }
    if (other.isNotEmpty()) {
        BlStatsSectionHeader(stringResource(R.string.map_other_modes), Modifier.padding(top = 12.dp))
        other.forEach { LeaderboardRow(it, onClick = { onOpen(it.leaderboardId) }, showMode = true) }
    }
    if (standard.isEmpty() && other.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.map_no_leaderboards_title),
            description = stringResource(R.string.map_no_leaderboards_description),
        )
    }
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun MapScreenPreview() {
    val map = PreviewMaps.ranked
    BlStatsTheme {
        BlStatsBackground {
            MapScreen(
                state = MapUiState(
                    header = MapHeader(map.info.name, map.info.author, map.info.mapper, coverUrl = null),
                    content = MapContent.Loaded(map),
                ),
                onEvent = {},
            )
        }
    }
}
