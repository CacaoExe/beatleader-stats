package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSearchField
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSortMenu
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRow
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRowSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.component.PreviewMaps
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHold
import io.github.nahaichukplaton.blstats.feature.maps.component.pagedRows
import io.github.nahaichukplaton.blstats.feature.maps.component.rememberRetryHold
import kotlinx.coroutines.flow.flowOf

/**
 * Список карт раздела: Ranked, Curated или All maps.
 *
 * @param onOpenMap открыть страницу этой карты.
 */
@Composable
fun MapListRoute(
    onOpenMap: (BeatMap) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MapListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val list by viewModel.list.collectAsStateWithLifecycle()
    MapListScreen(
        state = state,
        shown = list?.query,
        maps = list?.maps?.collectAsLazyPagingItems(),
        onEvent = { event ->
            if (event is MapListEvent.OpenMap) onOpenMap(event.map) else viewModel.onEvent(event)
        },
        modifier = modifier,
    )
}

/**
 * @param shown запрос, с которым загружен [maps]; [state] меняется раньше списка. `null`, пока не прочитана
 * сохранённая сортировка.
 */
@Composable
fun MapListScreen(
    state: MapListUiState,
    shown: MapListQuery?,
    maps: LazyPagingItems<BeatMap>?,
    onEvent: (MapListEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Новый запрос — новый список с начала; поворот и возврат на экран место сохраняют.
    val listState = rememberSaveable(shown, saver = LazyListState.Saver) { LazyListState() }
    val retryHold = rememberRetryHold(maps)
    // Список заканчивается над клавиатурой, иначе нижние строки не докрутить, пока она открыта.
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        BlStatsSearchField(
            query = state.query,
            onQueryChange = { onEvent(MapListEvent.QueryChanged(it)) },
            placeholder = stringResource(R.string.maps_search_hint),
            onSearch = {
                onEvent(MapListEvent.SearchSubmitted)
                // Если поиск по этому тексту не удался, «Search» его повторяет. Список другого текста не трогаем.
                if (shown?.search == state.query.trim() && maps?.loadState?.refresh is LoadState.Error) {
                    retryHold.start()
                    maps.retry()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "controls", contentType = "controls") { Controls(state, onEvent) }
            if (state.hasStars && state.starsExpanded) {
                item(key = "stars", contentType = "stars") { StarsCard(state.stars, onEvent) }
            }
            if (shown != null && maps != null) mapRows(shown, maps, retryHold, onEvent)
        }
    }
}

/** Фильтр слева, сортировка справа; не поместится рядом — сортировка перенесётся. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(state: MapListUiState, onEvent: (MapListEvent) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.hasStars) {
            StarsChip(
                range = state.stars,
                expanded = state.starsExpanded,
                onClick = { onEvent(MapListEvent.StarsToggled) },
                // Между кнопкой и меню всегда есть просвет, даже когда они помещаются впритык.
                modifier = Modifier.padding(end = 8.dp),
            )
        } else {
            // Меню остаётся у правого края, как в Ranked.
            Spacer(modifier = Modifier)
        }
        if (state.sort != null) {
            SortOrSearchOrder(searching = state.query.isNotBlank()) {
                BlStatsSortMenu(
                    options = state.sortOptions,
                    selected = state.sort,
                    label = { stringResource(it.labelRes()) },
                    onSelect = { onEvent(MapListEvent.SortSelected(it)) },
                )
            }
        }
    }
}

/**
 * Меню сортировки, а при поиске — «Best matches first»: первыми сервер ставит лучшие совпадения, какой бы ни была
 * сортировка. Подпись занимает место меню: оно измеряется, но не размещается, поэтому строки ниже не сдвигаются.
 * Подпись уже меню и прижата к правому краю, а если место перенеслось под фильтр — к левому.
 */
@Composable
private fun SortOrSearchOrder(searching: Boolean, menu: @Composable () -> Unit) {
    Layout(
        content = {
            Box(if (searching) Modifier.clearAndSetSemantics {} else Modifier) { menu() }
            if (searching) {
                Text(
                    text = stringResource(R.string.maps_best_matches),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) { measurables, constraints ->
        val menuPlaceable = measurables.first().measure(constraints)
        val label = measurables.getOrNull(1)?.measure(Constraints(maxWidth = menuPlaceable.width))
        layout(menuPlaceable.width, menuPlaceable.height) {
            if (label == null) {
                menuPlaceable.placeRelative(0, 0)
            } else {
                val wrapped = coordinates?.positionInParent()?.x == 0f
                val x = if (wrapped) 0 else menuPlaceable.width - label.width
                label.placeRelative(x, (menuPlaceable.height - label.height) / 2)
            }
        }
    }
}

private fun MapListSort.labelRes(): Int = when (this) {
    MapListSort.Newest -> R.string.maps_sort_newest
    MapListSort.Stars -> R.string.maps_sort_stars
    MapListSort.Plays -> R.string.maps_sort_plays
    MapListSort.Votes -> R.string.maps_sort_votes
    MapListSort.Duration -> R.string.maps_sort_duration
    MapListSort.Name -> R.string.maps_sort_name
}

private fun LazyListScope.mapRows(
    query: MapListQuery,
    maps: LazyPagingItems<BeatMap>,
    retryHold: RetryHold,
    onEvent: (MapListEvent) -> Unit,
) {
    val searching = query.search.isNotEmpty()
    val filtered = query.stars != StarsRange.All
    pagedRows(
        items = maps,
        prefix = "maps",
        key = { it.id },
        retryHold = retryHold,
        emptyTitle = {
            stringResource(if (searching || filtered) R.string.maps_not_found_title else R.string.maps_empty_title)
        },
        emptyDescription = {
            when {
                searching && filtered -> stringResource(R.string.maps_not_found_search_stars, query.search)
                searching -> stringResource(R.string.maps_not_found_search, query.search)
                filtered -> stringResource(R.string.maps_not_found_stars)
                else -> stringResource(R.string.maps_empty_description)
            }
        },
        skeleton = { shimmer -> MapRowSkeleton(shimmer) },
        row = { map -> MapRow(map = map, onClick = { onEvent(MapListEvent.OpenMap(map)) }) },
    )
}

@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun MapListScreenPreview() {
    BlStatsTheme {
        BlStatsBackground {
            MapListScreen(
                state = MapListUiState(
                    section = MapListSection.Ranked,
                    sort = MapListSort.Newest,
                    stars = StarsRange(from = 8, to = 10),
                    starsExpanded = true,
                ),
                shown = MapListQuery(MapListSort.Newest),
                maps = flowOf(PagingData.from(listOf(PreviewMaps.ranked, PreviewMaps.unranked)))
                    .collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}
