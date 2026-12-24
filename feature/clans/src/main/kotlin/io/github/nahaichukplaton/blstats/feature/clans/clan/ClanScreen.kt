package io.github.nahaichukplaton.blstats.feature.clans.clan

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.SampleClansPreview
import io.github.nahaichukplaton.blstats.feature.clans.rememberRetryHold
import kotlinx.coroutines.flow.flowOf

/** Место истории в списке: сразу под шапкой. */
private const val HistoryIndex = 1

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
    val retryHold = rememberRetryHold(members ?: maps)
    val historyPoints = remember(state.history) { state.history?.chartPoints() }
    val showsHistory = historyPoints == null || historyPoints.size >= MinHistoryPoints
    val tabsIndex = if (showsHistory) 2 else 1
    ScrollToTabsOnChange(listState = listState, tab = state.tab, tabsIndex = tabsIndex)
    KeepRowsWithoutHistory(listState = listState, showsHistory = showsHistory)
    val header = state.header
    if (header is ClanHeader.Failed) {
        ErrorState(
            error = header.error,
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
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
            if (header is ClanHeader.Loaded) {
                ClanHeaderBlock(details = header.details, onOpenLink = { onEvent(ClanEvent.OpenLink(it)) })
            } else {
                ClanHeaderPlaceholder()
            }
        }
        if (showsHistory) {
            item(key = "history", contentType = "history") {
                if (historyPoints == null) {
                    ClanHistoryPlaceholder(expanded = state.historyExpanded)
                } else {
                    ClanHistoryCard(
                        points = historyPoints,
                        mode = state.historyMode,
                        expanded = state.historyExpanded,
                        onEvent = onEvent,
                    )
                }
            }
        }
        if (header is ClanHeader.Loaded) {
            item(key = TabsKey, contentType = TabsKey) { ClanTabs(state = state, onEvent = onEvent) }
            if (members != null) memberRows(members, retryHold, onEvent)
            if (maps != null) mapRows(maps, state.mapSort, retryHold, onEvent)
        } else {
            tabsPlaceholder(state)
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
 * выезжает шапка. Если вкладок за заглушкой не было видно, список встаёт на них. Наверху экрана сдвигать нечего, там
 * список просто поднимается. То же происходит при возврате, если история оказалась пустой, пока экран был закрыт.
 */
@Composable
private fun KeepRowsWithoutHistory(listState: LazyListState, showsHistory: Boolean) {
    var showedHistory by rememberSaveable { mutableStateOf(showsHistory) }
    // Эффект срабатывает до измерения списка, поэтому кадра со сдвигом нет, а `layoutInfo` ещё прежний.
    SideEffect {
        if (showedHistory && !showsHistory) listState.moveUpWithoutHistory()
        showedHistory = showsHistory
    }
}

/** Вкладки встают на место истории, под номер [HistoryIndex]. */
private fun LazyListState.moveUpWithoutHistory() {
    val visibleItems = layoutInfo.visibleItemsInfo
    val tabs = visibleItems.firstOrNull { it.key == TabsKey }
    val firstIndex = firstVisibleItemIndex
    when {
        tabs != null -> requestScrollToItem(index = HistoryIndex, scrollOffset = -tabs.offset)
        firstIndex == HistoryIndex -> requestScrollToItem(index = HistoryIndex)
        // После возврата список ещё не измерен и ключей строк не знает, только номер: он стал на один меньше.
        visibleItems.isEmpty() && firstIndex > HistoryIndex ->
            requestScrollToItem(index = firstIndex - 1, scrollOffset = firstVisibleItemScrollOffset)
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
private fun ClanScreenLoadingPreview() {
    BlStatsTheme {
        Surface { ClanScreen(state = ClanUiState(tag = "UKR"), members = null, maps = null, onEvent = {}) }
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
