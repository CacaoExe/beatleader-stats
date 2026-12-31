package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSectionHeader
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRow
import io.github.nahaichukplaton.blstats.feature.maps.component.MapRowSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.component.PreviewMaps

/** Сколько карт видно в свёрнутой подборке. */
private const val CollapsedCount = 3

/** Высота текстовой кнопки: заголовок без кнопки занимает столько же, и после загрузки строки не сдвигаются. */
private val HeaderMinHeight = 48.dp

/** Подборки одна под другой. Если не загрузилась ни одна, вместо них стоит общая ошибка. */
@Composable
fun TrendingScreen(state: TrendingUiState, onEvent: (TrendingEvent) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val commonError = state.commonError
        val visible = state.visibleSections
        if (commonError != null) {
            item(key = "error", contentType = "error") {
                ErrorState(error = commonError, onRetry = { onEvent(TrendingEvent.RetryAll) })
            }
        } else {
            TrendingKind.entries.forEach { kind ->
                section(
                    kind = kind,
                    content = visible[kind] ?: TrendingContent.Loading,
                    expanded = kind in state.expanded,
                    onEvent = onEvent,
                )
            }
        }
    }
}

private fun LazyListScope.section(
    kind: TrendingKind,
    content: TrendingContent,
    expanded: Boolean,
    onEvent: (TrendingEvent) -> Unit,
) {
    val canExpand = content is TrendingContent.Loaded && content.maps.size > CollapsedCount
    item(key = "$kind-header", contentType = "header") {
        SectionHeader(
            title = stringResource(kind.titleRes()),
            expanded = expanded.takeIf { canExpand },
            onToggle = { onEvent(TrendingEvent.ExpandToggled(kind)) },
        )
    }
    when (content) {
        TrendingContent.Loading -> item(key = "$kind-loading", contentType = "loading") {
            SkeletonList(
                count = CollapsedCount,
                contentDescription = stringResource(R.string.maps_loading),
            ) { shimmer ->
                MapRowSkeleton(shimmer, hasPlace = true, hasCaption = kind != TrendingKind.TopVoted)
            }
        }
        is TrendingContent.Failed -> item(key = "$kind-error", contentType = "error") {
            ErrorState(error = content.error, onRetry = { onEvent(TrendingEvent.Retry(kind)) })
        }
        is TrendingContent.Loaded -> if (content.maps.isEmpty()) {
            item(key = "$kind-empty", contentType = "empty") { EmptySection() }
        } else {
            itemsIndexed(
                items = if (expanded) content.maps else content.maps.take(CollapsedCount),
                // Одна и та же карта бывает в нескольких подборках, поэтому ключ — место в своей.
                key = { index, _ -> "$kind-$index" },
                contentType = { _, _ -> "map" },
            ) { index, item ->
                MapRow(
                    map = item.map,
                    onClick = { onEvent(TrendingEvent.OpenMap(item.map)) },
                    place = index + 1,
                    caption = item.caption(),
                )
            }
        }
    }
}

/**
 * Название подборки и кнопка справа; не поместятся рядом — кнопка перенесётся под название.
 *
 * @param expanded раскрыта ли подборка; `null` — раскрывать нечего, и кнопки нет.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionHeader(title: String, expanded: Boolean?, onToggle: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().heightIn(min = HeaderMinHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BlStatsSectionHeader(title)
        if (expanded != null) {
            val action = stringResource(if (expanded) R.string.trending_show_less else R.string.trending_show_more)
            // Кнопок на экране несколько: TalkBack называет, к какой подборке относится каждая.
            val spoken = stringResource(R.string.trending_toggle_spoken, action, title)
            TextButton(
                onClick = onToggle,
                modifier = Modifier.semantics { contentDescription = spoken },
                // Без отступов по бокам текст стоит вровень с краем карточек.
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                Text(action)
            }
        }
    }
}

@Composable
private fun EmptySection() {
    Text(
        text = stringResource(R.string.trending_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@StringRes
private fun TrendingKind.titleRes(): Int = when (this) {
    TrendingKind.Today -> R.string.trending_today
    TrendingKind.Week -> R.string.trending_week
    TrendingKind.TopVoted -> R.string.trending_top_voted
    TrendingKind.NewPopular -> R.string.trending_new_popular
    TrendingKind.BeatSaver -> R.string.trending_beatsaver
}

/** «50 plays» или «120 upvotes»; `null`, если числа у подборки нет. Про единицу — см. `map_one_attempt`. */
@Composable
private fun TrendingMap.caption(): String? {
    val plays = plays
    val upvotes = upvotes
    return when {
        plays == 1 -> stringResource(R.string.trending_one_play)
        plays != null -> pluralStringResource(R.plurals.trending_plays, plays, formatCount(plays, currentLocale()))
        upvotes == 1 -> stringResource(R.string.trending_one_upvote)
        upvotes != null ->
            pluralStringResource(R.plurals.trending_upvotes, upvotes, formatCount(upvotes, currentLocale()))
        else -> null
    }
}

@Suppress("MagicNumber") // Выдуманные значения для превью.
@Preview(widthDp = 393, heightDp = 851)
@Composable
private fun TrendingScreenPreview() {
    val maps = listOf(PreviewMaps.unranked, PreviewMaps.ranked, PreviewMaps.unranked, PreviewMaps.ranked)
        .mapIndexed { index, map -> TrendingMap(map, plays = 50 - index, upvotes = null) }
    BlStatsTheme {
        BlStatsBackground {
            TrendingScreen(
                state = TrendingUiState(
                    sections = mapOf(
                        TrendingKind.Today to TrendingContent.Loaded(maps),
                        TrendingKind.Week to TrendingContent.Failed(DataError.Network),
                        TrendingKind.TopVoted to TrendingContent.Loaded(emptyList()),
                    ),
                ),
                onEvent = {},
            )
        }
    }
}
