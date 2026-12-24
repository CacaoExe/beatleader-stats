package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private val TitleRowMinHeight = 48.dp
private val ArrowSize = 24.dp
private const val HalfTurn = 180f

/**
 * Строка заголовка и, если карточка [expanded], переключатель в ней же, слева от стрелки. Когда места в строке мало
 * (узкий экран, крупный шрифт), переключатель встаёт под неё.
 *
 * Переключатель лежит поверх строки, а не внутри: иначе его семантика слилась бы с кнопкой заголовка.
 */
@Composable
internal fun HistoryHeader(expanded: Boolean, mode: ChartMode, onEvent: (ProfileEvent) -> Unit) {
    val inset = BlStatsTheme.shapes.cardContentInset
    Layout(
        content = {
            HistoryTitleRow(expanded = expanded, onClick = { onEvent(ProfileEvent.HistoryExpandedChanged(!expanded)) })
            if (expanded) {
                ChartModeSwitch(mode = mode, onModeSelected = { onEvent(ProfileEvent.ChartModeSelected(it)) })
            }
        },
    ) { measurables, constraints ->
        // Забираем боковой отступ, который `BlStatsCard` положил вокруг содержимого, чтобы нажимались и края строки.
        val side = inset.roundToPx()
        val rowWidth = constraints.maxWidth + side * 2
        val padding = HistoryCardPadding.roundToPx()
        val title = measurables.first()
        val switch = measurables.getOrNull(1)
            ?.measure(Constraints(maxWidth = (constraints.maxWidth - padding * 2).coerceAtLeast(0)))
        val switchWidth = switch?.width ?: 0
        val switchHeight = switch?.height ?: 0
        val fits = title.maxIntrinsicWidth(Constraints.Infinity) + switchWidth + padding * 2 <= rowWidth
        val row = title.measure(
            Constraints(
                minWidth = rowWidth,
                maxWidth = rowWidth,
                minHeight = if (switch != null && fits) switchHeight + padding * 2 else 0,
            ),
        )
        val height = if (switch == null || fits) row.height else row.height + switchHeight + padding
        layout(constraints.maxWidth, height) {
            row.placeRelative(-side, 0)
            val end = constraints.maxWidth - padding - switchWidth
            if (fits) {
                switch?.placeRelative(end - ArrowSize.roundToPx() - padding, (row.height - switchHeight) / 2)
            } else {
                switch?.placeRelative(end, row.height)
            }
        }
    }
}

/** Заголовок во всю ширину карточки: нажатие раскрывает и сворачивает её. Рябь обрезает форма карточки. */
@Composable
private fun HistoryTitleRow(expanded: Boolean, onClick: () -> Unit) {
    val inset = BlStatsTheme.shapes.cardContentInset
    val state = stringResource(if (expanded) R.string.profile_chart_expanded else R.string.profile_chart_collapsed)
    Row(
        modifier = Modifier
            .clickable(
                onClickLabel = stringResource(
                    if (expanded) R.string.profile_chart_hide else R.string.profile_chart_show,
                ),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                heading()
                stateDescription = state
            }
            .heightIn(min = TitleRowMinHeight)
            .padding(horizontal = inset + HistoryCardPadding, vertical = HistoryCardPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.profile_chart_title), style = MaterialTheme.typography.titleMedium)
        Icon(
            painter = painterResource(DsR.drawable.ds_ic_arrow_drop_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ArrowSize).rotate(if (expanded) HalfTurn else 0f),
        )
    }
}

@Composable
private fun ChartModeSwitch(mode: ChartMode, onModeSelected: (ChartMode) -> Unit, modifier: Modifier = Modifier) {
    BlStatsSegmentedSwitch(
        options = ChartMode.entries,
        selected = mode,
        label = {
            stringResource(
                when (it) {
                    ChartMode.Rank -> R.string.profile_chart_rank
                    ChartMode.Pp -> R.string.profile_chart_pp
                },
            )
        },
        onSelect = onModeSelected,
        modifier = modifier,
    )
}
