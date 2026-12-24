package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers

private val PagerSpacing = 4.dp
private val LabelPadding = 4.dp

/**
 * Полоса страниц рейтинга: «Previous», «Page 2 of 6,687» и «Next».
 *
 * Всё стоит в один ряд, а если не помещается (крупный шрифт, узкий экран), подпись встаёт над кнопками. Место
 * считается по самой широкой подписи рейтинга, поэтому при листании раскладка не меняется.
 *
 * @param onLabelClick нажатие на подпись: выбор страницы по номеру.
 */
@Composable
internal fun RankingPager(
    page: Int,
    pageCount: Int,
    onPageSelected: (Int) -> Unit,
    onLabelClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previousDescription = stringResource(R.string.search_page_previous_description)
    val nextDescription = stringResource(R.string.search_page_next_description)
    val labelStyle = MaterialTheme.typography.labelLarge.tabularNumbers()
    Layout(
        // Порядок содержимого — порядок measurables в measurePager.
        content = {
            BlStatsButton(
                text = stringResource(R.string.search_page_previous),
                onClick = { onPageSelected(page - 1) },
                modifier = Modifier.semantics { contentDescription = previousDescription },
                style = BlStatsButtonStyle.Secondary,
                enabled = page > 1,
            )
            BlStatsButton(
                text = stringResource(R.string.search_page_next),
                onClick = { onPageSelected(page + 1) },
                modifier = Modifier.semantics { contentDescription = nextDescription },
                style = BlStatsButtonStyle.Secondary,
                enabled = page < pageCount,
            )
            val goToPage = stringResource(R.string.search_page_go_to)
            TextButton(
                onClick = onLabelClick,
                // Номер меняется сразу после нажатия на кнопку: TalkBack его объявляет.
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    onClick(label = goToPage, action = null)
                },
                contentPadding = PaddingValues(horizontal = LabelPadding),
            ) {
                Text(text = pageLabel(page, pageCount), style = labelStyle, softWrap = false)
            }
            // Не рисуется: по нему меряется самая широкая подпись.
            Text(
                text = pageLabel(pageCount, pageCount),
                modifier = Modifier
                    .padding(horizontal = LabelPadding)
                    .clearAndSetSemantics {},
                style = labelStyle,
                softWrap = false,
            )
        },
        modifier = modifier.semantics { isTraversalGroup = true },
        measurePolicy = { measurables, constraints -> measurePager(measurables, constraints) },
    )
}

private fun MeasureScope.measurePager(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
    val (previousButton, nextButton, labelButton) = measurables
    val widestLabel = measurables.last()
    val width = constraints.maxWidth
    val gap = PagerSpacing.roundToPx()
    val loose = Constraints(maxWidth = width)
    val labelWidth = maxOf(
        labelButton.maxIntrinsicWidth(Constraints.Infinity),
        widestLabel.maxIntrinsicWidth(Constraints.Infinity),
    )
    val previous = previousButton.measure(loose)
    val next = nextButton.measure(Constraints(maxWidth = (width - previous.width - gap).coerceAtLeast(0)))
    val label = labelButton.measure(loose)
    val oneRow = previous.width + next.width + labelWidth + gap * 2 <= width
    val buttonsHeight = maxOf(previous.height, next.height)
    val rowHeight = if (oneRow) maxOf(buttonsHeight, label.height) else buttonsHeight
    val rowTop = if (oneRow) 0 else label.height
    return layout(width, rowTop + rowHeight) {
        previous.placeRelative(0, rowTop + (rowHeight - previous.height) / 2)
        next.placeRelative(width - next.width, rowTop + (rowHeight - next.height) / 2)
        val centered = (width - label.width) / 2
        if (oneRow) {
            // Кнопки разной ширины: подпись стоит по центру полосы, пока не задевает одну из них.
            val x = centered.coerceIn(previous.width + gap, width - next.width - gap - label.width)
            label.placeRelative(x, (rowHeight - label.height) / 2)
        } else {
            label.placeRelative(centered, 0)
        }
    }
}

@Composable
private fun pageLabel(page: Int, pageCount: Int): String {
    val locale = currentLocale()
    return stringResource(R.string.search_page_label, formatCount(page, locale), formatCount(pageCount, locale))
}

@Preview(widthDp = 393)
@Composable
private fun RankingPagerPreview() {
    BlStatsTheme {
        BlStatsBackground { RankingPager(page = 2, pageCount = 6_687, onPageSelected = {}, onLabelClick = {}) }
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun RankingPagerLargeFontPreview() {
    BlStatsTheme {
        BlStatsBackground { RankingPager(page = 1, pageCount = 6_687, onPageSelected = {}, onLabelClick = {}) }
    }
}
