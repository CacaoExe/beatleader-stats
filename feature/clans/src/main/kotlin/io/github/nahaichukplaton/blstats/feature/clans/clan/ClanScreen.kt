package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.CapturedMap
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.SampleClansPreview
import kotlinx.coroutines.flow.flowOf

private val HeaderPlaceholderHeight = 160.dp

/**
 * Экран клана по тегу.
 *
 * @param onOpenPlayer открыть профиль игрока.
 * @param onOpenMapLeaderboard открыть лидерборд карты.
 */
@Composable
fun ClanRoute(
    onOpenPlayer: (playerId: String) -> Unit,
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Собирается только список открытой вкладки: вторая не запрашивает сеть, пока на неё не перешли.
    val members = if (state.tab == ClanTab.Members) viewModel.members.collectAsLazyPagingItems() else null
    val maps = if (state.tab == ClanTab.Maps) viewModel.capturedMaps.collectAsLazyPagingItems() else null
    ClanScreen(
        state = state,
        members = members,
        maps = maps,
        onEvent = { event ->
            when (event) {
                is ClanEvent.OpenPlayer -> onOpenPlayer(event.playerId)
                is ClanEvent.OpenMap -> onOpenMapLeaderboard(event.leaderboardId)
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

/**
 * @param members список участников; нужен только на вкладке [ClanTab.Members], на другой `null`.
 * @param maps список захваченных карт; нужен только на вкладке [ClanTab.Maps], на другой `null`.
 */
@Composable
fun ClanScreen(
    state: ClanUiState,
    members: LazyPagingItems<Player>?,
    maps: LazyPagingItems<CapturedMap>?,
    onEvent: (ClanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Шапка, переключатель и обе вкладки живут в одном списке: при смене вкладки в глубине списка переключатель
    // уезжает за верх экрана, поэтому возвращаем список к нему.
    LaunchedEffect(state.tab) {
        if (listState.firstVisibleItemIndex > 1) listState.scrollToItem(1)
    }
    val header = state.header
    if (header is ClanHeader.Failed) {
        ErrorState(
            error = header.error,
            modifier = modifier.fillMaxSize(),
            onRetry = { onEvent(ClanEvent.Retry) },
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header", contentType = "header") {
            when (header) {
                is ClanHeader.Loaded -> ClanHeaderBlock(header.details)
                else -> {
                    val shimmer = rememberShimmer()
                    val description = stringResource(R.string.clan_loading)
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HeaderPlaceholderHeight)
                            .clearAndSetSemantics { contentDescription = description },
                        shimmer = shimmer,
                    )
                }
            }
        }
        if (header is ClanHeader.Loaded) {
            item(key = "tabs", contentType = "tabs") {
                BlStatsSegmentedSwitch(
                    options = ClanTab.entries,
                    selected = state.tab,
                    label = {
                        stringResource(
                            when (it) {
                                ClanTab.Members -> R.string.clan_tab_members
                                ClanTab.Maps -> R.string.clan_tab_maps
                            },
                        )
                    },
                    onSelect = { onEvent(ClanEvent.TabSelected(it)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            when (state.tab) {
                ClanTab.Members -> if (members != null) memberRows(members, onEvent)
                ClanTab.Maps -> if (maps != null) capturedMapRows(maps, onEvent)
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClanScreenPreview() {
    BlStatsTheme {
        Surface {
            ClanScreen(
                state = ClanUiState(tag = "UKR", header = ClanHeader.Loaded(SampleClansPreview.details)),
                members = flowOf(PagingData.from(SampleClansPreview.members)).collectAsLazyPagingItems(),
                maps = null,
                onEvent = {},
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClanScreenMapsPreview() {
    BlStatsTheme {
        Surface {
            ClanScreen(
                state = ClanUiState(
                    tag = "UKR",
                    header = ClanHeader.Loaded(SampleClansPreview.details),
                    tab = ClanTab.Maps,
                ),
                members = null,
                maps = flowOf(PagingData.from(SampleClansPreview.maps)).collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}
