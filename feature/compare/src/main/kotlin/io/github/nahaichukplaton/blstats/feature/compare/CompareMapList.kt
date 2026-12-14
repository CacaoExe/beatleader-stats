package io.github.nahaichukplaton.blstats.feature.compare

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCardDivider
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSearchField
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSortMenu
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Score

@StringRes
private fun MapSort.labelRes(): Int = when (this) {
    MapSort.AccuracyDiff -> R.string.compare_sort_diff
    MapSort.PpA -> R.string.compare_sort_pp
    MapSort.Date -> R.string.compare_sort_date
    MapSort.Accuracy -> R.string.compare_sort_accuracy
    MapSort.Stars -> R.string.compare_sort_stars
    MapSort.Rank -> R.string.compare_sort_rank
    MapSort.Mistakes -> R.string.compare_sort_mistakes
    MapSort.Pauses -> R.string.compare_sort_pauses
}

/** Поиск по картам, сортировка таблицы и фильтр «только общие». */
@Composable
internal fun MapControls(
    sort: MapSort,
    onlyCommon: Boolean,
    query: String,
    onEvent: (CompareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BlStatsSearchField(
            query = query,
            onQueryChange = { onEvent(CompareEvent.QueryChanged(it)) },
            placeholder = stringResource(R.string.compare_search_hint),
            modifier = Modifier.fillMaxWidth(),
        )
        BlStatsSortMenu(
            options = MapSort.entries,
            selected = sort,
            label = { stringResource(it.labelRes()) },
            onSelect = { onEvent(CompareEvent.SortSelected(it)) },
        )
        BlStatsSegmentedSwitch(
            options = listOf(false, true),
            selected = onlyCommon,
            label = {
                if (it) stringResource(R.string.compare_only_common) else stringResource(R.string.compare_all_maps)
            },
            onSelect = { onEvent(CompareEvent.OnlyCommonChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Отступ содержимого карточки уровня от её краёв. */
private val MapCardPadding = 12.dp

/** Просвет между кнопкой и цифрами игроков, а при переносе кнопки под цифры — между ними и кнопкой. */
private val ButtonGap = 8.dp

/**
 * Ряд из столбца игрока A, кнопки и столбца игрока B (ровно три дочерних элемента, в таком порядке).
 *
 * Столбцы прижаты к краям ряда и стоят на одном уровне. Кнопка стоит по центру ряда между ними, если самое длинное
 * слово её подписи помещается между столбцами, и ужимается до этой ширины: подпись переносится по пробелу, слово не
 * рвётся. Не помещается — кнопка уходит под цифры, тоже по центру. Рядом с кнопкой цифры центрируются по высоте.
 */
@Composable
private fun ScoreButtonsRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val (first, button, last) = measurables
        val width = constraints.maxWidth
        val gap = ButtonGap.roundToPx()
        val a = first.measure(Constraints(maxWidth = width))
        val b = last.measure(Constraints(maxWidth = width))
        val numbersHeight = maxOf(a.height, b.height)
        // Симметрично относительно середины: кнопка стоит по центру ряда, а не по центру остатка.
        val room = (width - 2 * (maxOf(a.width, b.width) + gap)).coerceAtLeast(0)
        val fitsBetween = button.minIntrinsicWidth(Constraints.Infinity) <= room
        val wanted = button.maxIntrinsicWidth(Constraints.Infinity)
        val buttonMax = minOf(wanted, if (fitsBetween) room else width)
        val placed = button.measure(Constraints(maxWidth = buttonMax))
        val height = if (fitsBetween) maxOf(numbersHeight, placed.height) else numbersHeight + gap + placed.height
        layout(width, height) {
            if (fitsBetween) {
                // Оба столбца на одной высоте, даже если у одного из них только прочерк.
                val numbersTop = (height - numbersHeight) / 2
                a.placeRelative(0, numbersTop)
                b.placeRelative(width - b.width, numbersTop)
                placed.placeRelative((width - placed.width) / 2, (height - placed.height) / 2)
            } else {
                a.placeRelative(0, 0)
                b.placeRelative(width - b.width, 0)
                placed.placeRelative((width - placed.width) / 2, numbersHeight + gap)
            }
        }
    }
}

/**
 * Карточка уровня: сверху обложка, название и сложность, под разделителем цифры игрока A у левого края, цифры
 * игрока B у правого и между ними кнопка «Сравнить» (точность, PP и ошибки; сами цифры не нажимаются).
 *
 * Обложка открывает хайлайт: реплей одного из игроков с точки превью карты.
 *
 * @param nameA ник игрока A — для описания его ячейки в TalkBack.
 * @param nameB то же для игрока B.
 * @param highlightOptions скоры строки с реплеем; пусто — обложка не нажимается.
 * @param onCompareStats нажата кнопка «Сравнить»: открыть окно сравнения этой карты.
 * @param onOpenHighlight выбран скор, хайлайт которого открыть.
 */
@Composable
internal fun MapRow(
    map: MapComparison,
    nameA: String,
    nameB: String,
    highlightOptions: List<HighlightOption>,
    onCompareStats: () -> Unit,
    onOpenHighlight: (Score) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showPpLine = listOfNotNull(map.scoreA, map.scoreB).any { it.pp > 0 }
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MapCardPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HighlightCover(
                map = map,
                options = highlightOptions,
                onOpenHighlight = onOpenHighlight,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = map.map.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DifficultyBadge(difficulty = map.difficulty)
            }
        }
        BlStatsCardDivider()
        // Цифры стоят от краёв карточки на MapCardPadding; отступ, который капсула уже добавила вокруг
        // содержимого, идёт в этот счёт, иначе цифрам не хватило бы ширины.
        val sidePadding = (MapCardPadding - BlStatsTheme.shapes.cardContentInset).coerceAtLeast(0.dp)
        ScoreButtonsRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePadding, vertical = 8.dp),
        ) {
            ScoreCell(
                score = map.scoreA,
                playerName = nameA,
                isWinner = map.winner == ComparisonSide.A,
                showPpLine = showPpLine,
                side = ComparisonSide.A,
            )
            BlStatsButton(
                text = stringResource(R.string.compare_stats_button),
                onClick = onCompareStats,
                style = BlStatsButtonStyle.Outline,
                pressScale = true,
            )
            ScoreCell(
                score = map.scoreB,
                playerName = nameB,
                isWinner = map.winner == ComparisonSide.B,
                showPpLine = showPpLine,
                side = ComparisonSide.B,
            )
        }
    }
}
