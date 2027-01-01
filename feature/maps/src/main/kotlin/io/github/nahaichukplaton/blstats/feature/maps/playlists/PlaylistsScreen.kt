package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.pagedRows
import io.github.nahaichukplaton.blstats.feature.maps.component.rememberRetryHold
import kotlinx.coroutines.flow.flowOf

/**
 * Избранные плейлисты BeatLeader.
 *
 * @param onOpenPlaylist открыть страницу этого плейлиста.
 */
@Composable
internal fun PlaylistsRoute(
    onOpenPlaylist: (FeaturedPlaylist) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    PlaylistsScreen(
        playlists = viewModel.playlists.collectAsLazyPagingItems(),
        onOpen = onOpenPlaylist,
        modifier = modifier,
    )
}

@Composable
internal fun PlaylistsScreen(
    playlists: LazyPagingItems<FeaturedPlaylist>,
    onOpen: (FeaturedPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryHold = rememberRetryHold(playlists)
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        pagedRows(
            items = playlists,
            prefix = "playlists",
            key = { it.id },
            retryHold = retryHold,
            emptyTitle = { stringResource(R.string.playlists_empty_title) },
            emptyDescription = { stringResource(R.string.maps_empty_description) },
            skeleton = { shimmer -> PlaylistRowSkeleton(shimmer) },
            row = { playlist -> PlaylistRow(playlist = playlist, onClick = { onOpen(playlist) }) },
        )
    }
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun PlaylistsScreenPreview() {
    BlStatsTheme {
        BlStatsBackground {
            PlaylistsScreen(
                playlists = flowOf(PagingData.from(PreviewPlaylists)).collectAsLazyPagingItems(),
                onOpen = {},
            )
        }
    }
}
