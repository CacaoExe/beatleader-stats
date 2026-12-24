package io.github.nahaichukplaton.blstats.feature.clans.clan

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSortMenu
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.SampleClansPreview
import kotlinx.coroutines.flow.flowOf

private val HeaderPlaceholderHeight = 160.dp

private const val TabsKey = "tabs"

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
    val context = LocalContext.current
    // Собирается только список открытой вкладки: вторая не запрашивает сеть, пока на неё не перешли.
    val members = if (state.tab == ClanTab.Members) viewModel.members(state.memberSort) else null
    val maps = if (state.tab == ClanTab.Maps) viewModel.maps(state.mapSort) else null
    ClanScreen(
        state = state,
        members = members?.collectAsLazyPagingItems(),
        maps = maps?.collectAsLazyPagingItems(),
        onEvent = { event ->
            when (event) {
                is ClanEvent.OpenPlayer -> onOpenPlayer(event.playerId)
                is ClanEvent.OpenMap -> onOpenMapLeaderboard(event.leaderboardId)
                is ClanEvent.OpenLink -> if (!context.openExternalLink(event.url)) {
                    Toast.makeText(context, R.string.clan_link_open_failed, Toast.LENGTH_SHORT).show()
                }
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

/**
 * @param members список участников; нужен только на вкладке [ClanTab.Members], на другой `null`.
 * @param maps список карт; нужен только на вкладке [ClanTab.Maps], на другой `null`.
 */
@Composable
fun ClanScreen(
    state: ClanUiState,
    members: LazyPagingItems<Player>?,
    maps: LazyPagingItems<ClanMap>?,
    onEvent: (ClanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val historyPoints = remember(state.history) { state.history?.chartPoints() }
    val showsHistory = historyPoints == null || historyPoints.size >= MinHistoryPoints
    val tabsIndex = if (showsHistory) 2 else 1
    ScrollToTabsOnChange(listState = listState, tab = state.tab, tabsIndex = tabsIndex)
    KeepRowsWithoutHistory(listState = listState, showsHistory = showsHistory)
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
                is ClanHeader.Loaded -> ClanHeaderBlock(
                    details = header.details,
                    onOpenLink = { onEvent(ClanEvent.OpenLink(it)) },
                )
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
            if (showsHistory) {
                item(key = "history", contentType = "history") {
                    if (historyPoints == null) {
                        ClanHistoryPlaceholder()
                    } else {
                        ClanHistoryCard(
                            points = historyPoints,
                            mode = state.historyMode,
                            onModeSelected = { onEvent(ClanEvent.HistoryModeSelected(it)) },
                        )
                    }
                }
            }
            item(key = TabsKey, contentType = TabsKey) { ClanTabs(state = state, onEvent = onEvent) }
            when (state.tab) {
                ClanTab.Members -> if (members != null) memberRows(members, onEvent)
                ClanTab.Maps -> if (maps != null) mapRows(maps, state.mapSort, onEvent)
            }
        }
    }
}

/**
 * Шапка, история, переключатель и обе вкладки живут в одном списке: при смене вкладки в глубине списка переключатель
 * уезжает за верх экрана, поэтому список возвращается к нему. При возврате на экран и повороте вкладка та же, и место
 * в списке остаётся.
 */
@Composable
private fun ScrollToTabsOnChange(listState: LazyListState, tab: ClanTab, tabsIndex: Int) {
    var shownTab by remember { mutableStateOf(tab) }
    LaunchedEffect(tab) {
        val isChanged = shownTab != tab
        shownTab = tab
        if (isChanged && listState.firstVisibleItemIndex > tabsIndex) listState.scrollToItem(tabsIndex)
    }
}

/**
 * История не пришла, и заглушка над вкладками пропадает: строки, до которых уже прокрутили, остаются на месте, а сверху
 * выезжает шапка. Наверху экрана сдвигать нечего, там список просто поднимается.
 */
@Composable
private fun KeepRowsWithoutHistory(listState: LazyListState, showsHistory: Boolean) {
    var showedHistory by remember { mutableStateOf(showsHistory) }
    // Эффект срабатывает до измерения списка, поэтому кадра со сдвигом нет, а `layoutInfo` ещё прежний.
    SideEffect {
        if (showedHistory && !showsHistory) {
            val tabs = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == TabsKey }
            if (tabs != null) listState.requestScrollToItem(index = 1, scrollOffset = -tabs.offset)
        }
        showedHistory = showsHistory
    }
}

/** Переключатель вкладок и меню сортировки открытой вкладки. */
@Composable
private fun ClanTabs(state: ClanUiState, onEvent: (ClanEvent) -> Unit) {
    Column {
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
        when (state.tab) {
            ClanTab.Members -> BlStatsSortMenu(
                options = ClanMemberSort.entries,
                selected = state.memberSort,
                label = {
                    stringResource(
                        when (it) {
                            ClanMemberSort.Pp -> R.string.clan_member_sort_pp
                            ClanMemberSort.Accuracy -> R.string.clan_member_sort_accuracy
                        },
                    )
                },
                onSelect = { onEvent(ClanEvent.MemberSortSelected(it)) },
            )
            ClanTab.Maps -> BlStatsSortMenu(
                options = ClanMapSort.entries,
                selected = state.mapSort,
                label = {
                    stringResource(
                        when (it) {
                            ClanMapSort.CapturedFirst -> R.string.clan_map_sort_captured_first
                            ClanMapSort.EasiestToLose -> R.string.clan_map_sort_easiest_to_lose
                            ClanMapSort.EasiestToCapture -> R.string.clan_map_sort_easiest_to_capture
                        },
                    )
                },
                onSelect = { onEvent(ClanEvent.MapSortSelected(it)) },
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClanScreenPreview() {
    BlStatsTheme {
        Surface {
            ClanScreen(
                state = ClanUiState(
                    tag = "UKR",
                    header = ClanHeader.Loaded(SampleClansPreview.details),
                    history = SampleClansPreview.history,
                ),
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
                    history = emptyList(),
                ),
                members = null,
                maps = flowOf(PagingData.from(SampleClansPreview.maps)).collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}
