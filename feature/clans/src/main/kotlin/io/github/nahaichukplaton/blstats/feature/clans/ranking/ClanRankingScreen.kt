package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSearchField
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSectionHeader
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSortMenu
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.indexedPagedRows

private const val HeaderType = "header"

/** Тот же клан есть и в «My clans», и в рейтинге, поэтому ключи блока с префиксом. */
private const val MyClanKeyPrefix = "my:"

/**
 * Рейтинг кланов.
 *
 * @param onOpenClan открыть экран клана с этим тегом.
 * @param onOpenGlobalMap открыть карту захватов.
 */
@Composable
fun ClanRankingRoute(
    onOpenClan: (tag: String) -> Unit,
    onOpenGlobalMap: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClanRankingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ranking by viewModel.ranking.collectAsStateWithLifecycle()
    ClanRankingScreen(
        state = state,
        shown = ranking?.query,
        clans = ranking?.clans?.collectAsLazyPagingItems(),
        onEvent = { event ->
            when (event) {
                is ClanRankingEvent.OpenClan -> onOpenClan(event.tag)
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
        onOpenGlobalMap = onOpenGlobalMap,
    )
}

/**
 * @param shown запрос, с которым загружен [clans]: значения и номера строк берутся по нему, а не по [state], который
 * меняется раньше списка. `null` вместе с [clans], пока не прочитана сохранённая сортировка.
 */
@Composable
fun ClanRankingScreen(
    state: ClanRankingUiState,
    shown: ClanRankingQuery?,
    clans: LazyPagingItems<ClanSummary>?,
    onEvent: (ClanRankingEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGlobalMap: () -> Unit = {},
) {
    // Новая сортировка или поиск — новый список с начала; поворот и возврат на экран место сохраняют.
    val listState = rememberSaveable(shown, saver = LazyListState.Saver) { LazyListState() }
    val numberWidth = rememberNumberWidth()
    val onRetry = {
        clans?.retry()
        onEvent(ClanRankingEvent.Retry)
    }
    // Список заканчивается над клавиатурой, иначе нижние строки не докрутить, пока она открыта.
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        BlStatsSearchField(
            query = state.query,
            onQueryChange = { onEvent(ClanRankingEvent.QueryChanged(it)) },
            placeholder = stringResource(R.string.clans_search_hint),
            onSearch = {
                onEvent(ClanRankingEvent.SearchSubmitted)
                // Если поиск по этому тексту не удался, «Search» его повторяет. Список другого текста не трогаем.
                val sameText = shown?.search == state.query.trim()
                if (sameText && clans?.loadState?.refresh is LoadState.Error) onRetry()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Всегда первый элемент: список держится за верхнюю видимую строку, и без него «My clans», которые
            // приходят позже рейтинга, вставали бы выше экрана.
            item(key = "controls", contentType = "controls") {
                Controls(
                    sort = state.sort,
                    onSortSelect = { onEvent(ClanRankingEvent.SortSelected(it)) },
                    onOpenGlobalMap = onOpenGlobalMap,
                )
            }
            if (shown != null && clans != null) {
                val myClansVisible = state.myClans.isNotEmpty() && state.query.isBlank()
                if (myClansVisible) myClans(state.myClans, shown.sort, numberWidth, onEvent)
                ranking(shown, clans, numberWidth, onRetry, onEvent)
            }
        }
    }
}

/**
 * Ряд действий над рейтингом. Кнопка стоит первой: меню сортировки появляется позже, когда прочитана сохранённая, и её
 * не сдвигает. Не поместится рядом — перенесётся меню.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(sort: ClanSort?, onSortSelect: (ClanSort) -> Unit, onOpenGlobalMap: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BlStatsButton(
            text = stringResource(R.string.global_map_open),
            onClick = onOpenGlobalMap,
            // В ряду между кнопкой и меню всегда есть просвет, даже когда они помещаются впритык.
            modifier = Modifier.padding(end = 8.dp),
            style = BlStatsButtonStyle.Secondary,
        )
        if (sort != null) {
            BlStatsSortMenu(
                options = ClanSort.entries,
                selected = sort,
                label = { stringResource(it.labelRes()) },
                onSelect = onSortSelect,
            )
        }
    }
}

private fun ClanSort.labelRes(): Int = when (this) {
    ClanSort.Captured -> R.string.clans_sort_captured
    ClanSort.Pp -> R.string.clans_sort_pp
    ClanSort.Accuracy -> R.string.clans_sort_accuracy
    ClanSort.Players -> R.string.clans_sort_players
    ClanSort.AverageRank -> R.string.clans_sort_average_rank
}

/** В этих сортировках сервер отдаёт не все кланы, и поиск может не найти существующий. */
private val ClanSort.leavesOutSmallClans: Boolean
    get() = this == ClanSort.Accuracy || this == ClanSort.AverageRank

private fun LazyListScope.myClans(
    clans: List<ClanSummary>,
    sort: ClanSort,
    numberWidth: Dp,
    onEvent: (ClanRankingEvent) -> Unit,
) {
    item(key = "my-header", contentType = HeaderType) {
        BlStatsSectionHeader(text = stringResource(R.string.clans_my_title))
    }
    items(items = clans, key = { MyClanKeyPrefix + it.id }, contentType = { "clans" }) { clan ->
        ClanRankingRow(
            clan = clan,
            sort = sort,
            number = clan.officialPlace(sort),
            numberWidth = numberWidth,
            onClick = { onEvent(ClanRankingEvent.OpenClan(clan.tag)) },
        )
    }
    item(key = "all-header", contentType = HeaderType) {
        // Список уже даёт 8 dp между элементами: ещё 16 dp сверху — вместе 24 dp до предыдущего блока.
        BlStatsSectionHeader(text = stringResource(R.string.clans_all_title), modifier = Modifier.padding(top = 16.dp))
    }
}

private fun LazyListScope.ranking(
    query: ClanRankingQuery,
    clans: LazyPagingItems<ClanSummary>,
    numberWidth: Dp,
    onRetry: () -> Unit,
    onEvent: (ClanRankingEvent) -> Unit,
) {
    val searching = query.search.isNotEmpty()
    // При поиске вне Captured номеров нет ни у кого, а «My clans» скрыты: пустой столбец не нужен.
    val numberColumn = numberWidth.takeIf { !searching || query.sort == ClanSort.Captured }
    indexedPagedRows(
        items = clans,
        prefix = "clans",
        key = { it.id },
        emptyTitle = {
            stringResource(if (searching) R.string.clans_search_empty_title else R.string.clans_empty_title)
        },
        emptyDescription = {
            when {
                !searching -> stringResource(R.string.clans_empty_description)
                query.sort.leavesOutSmallClans ->
                    stringResource(R.string.clans_search_empty_description_partial, query.search)
                else -> stringResource(R.string.clans_search_empty_description, query.search)
            }
        },
        skeleton = { shimmer -> ClanRowSkeleton(numberWidth = numberColumn, shimmer = shimmer) },
        onRetry = onRetry,
        row = { index, clan ->
            ClanRankingRow(
                clan = clan,
                sort = query.sort,
                number = if (searching) clan.officialPlace(query.sort) else index + 1,
                numberWidth = numberColumn,
                onClick = { onEvent(ClanRankingEvent.OpenClan(clan.tag)) },
            )
        },
    )
}

/** Место клана вне общего списка: известно только для [ClanSort.Captured], это [ClanSummary.rank]. */
private fun ClanSummary.officialPlace(sort: ClanSort): Int? = rank.takeIf { sort == ClanSort.Captured }
