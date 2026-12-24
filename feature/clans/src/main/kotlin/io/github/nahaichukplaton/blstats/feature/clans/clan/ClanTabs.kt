package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSortMenu
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.feature.clans.R

internal const val TabsKey = "tabs"

private const val SkeletonCount = 6

/** Невидимое поле меню сортировки сверху и снизу: сама кнопка ниже своей области нажатия в 48 dp. */
private val SortMenuTouchMargin = 8.dp

/** Теги для тестов: вкладки (и их заглушка) и заглушка строк под ними. */
internal const val ClanTabsTag = "clan-tabs"
internal const val ClanRowsPlaceholderTag = "clan-rows-placeholder"

/** Переключатель вкладок и меню сортировки открытой вкладки. */
@Composable
internal fun ClanTabs(state: ClanUiState, onEvent: (ClanEvent) -> Unit) {
    TabsColumn {
        TabSwitch(state = state, onEvent = onEvent)
        TabSortMenu(state = state, onEvent = onEvent)
    }
}

/**
 * Вкладки и меню под ними; раскладка общая с заглушкой. Нижнее поле меню заходит в промежуток списка, поэтому на вид
 * от меню до строк столько же, сколько до вкладок, а область нажатия остаётся полной.
 */
@Composable
private fun TabsColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.testTag(ClanTabsTag).layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height - SortMenuTouchMargin.roundToPx()) { placeable.place(0, 0) }
        },
    ) { content() }
}

@Composable
private fun TabSwitch(state: ClanUiState, onEvent: (ClanEvent) -> Unit) {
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

@Composable
private fun TabSortMenu(state: ClanUiState, onEvent: (ClanEvent) -> Unit) {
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

/**
 * Место вкладок и строк открытой вкладки, пока грузится шапка. Настоящие вкладки здесь не показываем: если шапка не
 * загрузится, весь экран займёт ошибка.
 */
internal fun LazyListScope.tabsPlaceholder(state: ClanUiState) {
    item(key = TabsKey, contentType = "tabs-placeholder") {
        val shimmer = rememberShimmer()
        TabsColumn {
            // Один сегмент: очертание всего переключателя в форме темы.
            SizedPlaceholder(shimmer = shimmer, shape = BlStatsTheme.shapes.segmentShape(0, 1)) {
                TabSwitch(state = state, onEvent = {})
            }
            SizedPlaceholder(shimmer = shimmer, inset = SortMenuTouchMargin) {
                TabSortMenu(state = state, onEvent = {})
            }
        }
    }
    item(key = "rows-placeholder", contentType = "rows-placeholder") {
        SkeletonList(count = SkeletonCount, modifier = Modifier.testTag(ClanRowsPlaceholderTag)) { shimmer ->
            when (state.tab) {
                ClanTab.Members -> MemberRowSkeleton(shimmer)
                ClanTab.Maps -> MapRowSkeleton(shimmer)
            }
        }
    }
}
