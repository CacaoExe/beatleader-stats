package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.feature.maps.R

private val ScreenPadding = 16.dp
private val TileGap = 12.dp

/** Уже этого (с поправкой на масштаб шрифта) подписи трёх плиток в ряд не помещаются. */
private val MinRowWidth = 230.dp

/** Первый экран раздела «Maps». */
@Composable
fun MapsRoute(
    onOpenSection: (MapListSection) -> Unit,
    onOpenTrending: () -> Unit,
    onOpenEvents: () -> Unit,
    onOpenPlaylists: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MapsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(MapsEvent.Shown)
        onPauseOrDispose {}
    }
    MapsScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                MapsEvent.Shown -> viewModel.onEvent(event)
                is MapsEvent.OpenCard -> when (event.card) {
                    MapsCard.Ranked -> onOpenSection(MapListSection.Ranked)
                    MapsCard.Trending -> onOpenTrending()
                    MapsCard.Curated -> onOpenSection(MapListSection.Curated)
                }
                MapsEvent.OpenAllMaps -> onOpenSection(MapListSection.All)
                MapsEvent.OpenEvents -> onOpenEvents()
                MapsEvent.OpenPlaylists -> onOpenPlaylists()
            }
        },
        modifier = modifier,
    )
}

/** Три большие карточки с обложками и под ними три плитки. */
@Composable
fun MapsScreen(state: MapsUiState, onEvent: (MapsEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(TileGap),
    ) {
        MapsCard.entries.forEach { card ->
            CoversCard(
                title = stringResource(card.titleRes()),
                description = stringResource(card.descriptionRes()),
                covers = state.covers[card].orEmpty(),
                onClick = { onEvent(MapsEvent.OpenCard(card)) },
            )
        }
        SmallTiles(onEvent)
    }
}

/** В ряд, а если подписям тесно — друг под другом. */
@Composable
private fun SmallTiles(onEvent: (MapsEvent) -> Unit) {
    val tiles: List<@Composable (Modifier) -> Unit> = listOf(
        { tileModifier ->
            MapsTile(R.string.maps_all, R.drawable.ic_maps_all, { onEvent(MapsEvent.OpenAllMaps) }, tileModifier)
        },
        { tileModifier ->
            MapsTile(R.string.maps_events, R.drawable.ic_maps_events, { onEvent(MapsEvent.OpenEvents) }, tileModifier)
        },
        { tileModifier ->
            MapsTile(
                R.string.maps_playlists,
                R.drawable.ic_maps_playlists,
                { onEvent(MapsEvent.OpenPlaylists) },
                tileModifier,
            )
        },
    )
    BoxWithConstraints {
        if (maxWidth / LocalDensity.current.fontScale >= MinRowWidth) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(TileGap),
            ) {
                tiles.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
                tiles.forEach { it(Modifier.fillMaxWidth()) }
            }
        }
    }
}

@StringRes
private fun MapsCard.titleRes(): Int = when (this) {
    MapsCard.Ranked -> R.string.maps_ranked
    MapsCard.Trending -> R.string.maps_trending
    MapsCard.Curated -> R.string.maps_curated
}

@StringRes
private fun MapsCard.descriptionRes(): Int = when (this) {
    MapsCard.Ranked -> R.string.maps_ranked_description
    MapsCard.Trending -> R.string.maps_trending_description
    MapsCard.Curated -> R.string.maps_curated_description
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun MapsScreenPreview() {
    BlStatsTheme {
        BlStatsBackground { MapsScreen(state = MapsUiState(), onEvent = {}) }
    }
}
