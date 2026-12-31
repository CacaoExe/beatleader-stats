package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.feature.maps.R
import kotlin.math.roundToInt
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val ChipBorderAlpha = 0.4f

/** Кнопка фильтра по звёздам: показывает выбранный диапазон и раскрывает [StarsCard]. */
@Composable
internal fun StarsChip(range: StarsRange, expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    val active = range != StarsRange.All
    val scheme = MaterialTheme.colorScheme
    val content = if (active) scheme.onSecondaryContainer else scheme.onSurface
    val spoken = stringResource(R.string.maps_stars_filter_spoken, spokenRange(range))
    val state = stringResource(if (expanded) R.string.maps_stars_expanded else R.string.maps_stars_collapsed)
    AssistChip(
        onClick = {
            // Клавиатура поиска закрыла бы ползунок.
            focusManager.clearFocus(force = true)
            onClick()
        },
        label = {
            // «★» TalkBack читает как «чёрная звезда», поэтому для него отдельная фраза.
            Text(text = rangeText(range), modifier = Modifier.semantics { contentDescription = spoken })
        },
        modifier = modifier.semantics { stateDescription = state },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (active) scheme.secondaryContainer else Color.Transparent,
            labelColor = content,
            trailingIconContentColor = if (active) content else scheme.onSurfaceVariant,
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = BlStatsTheme.palette.accentEnd.copy(alpha = ChipBorderAlpha),
        ),
        trailingIcon = {
            Icon(
                painter = painterResource(DsR.drawable.ds_ic_arrow_drop_down),
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}

/** Карточка с ползунком на два конца. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StarsCard(range: StarsRange, onEvent: (MapListEvent) -> Unit, modifier: Modifier = Modifier) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                text = stringResource(R.string.maps_stars_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            StarsSlider(range, onEvent)
            // Одной фразой: крайнее правое положение ползунок читает как число, а не как «без границы».
            val selected = stringResource(R.string.maps_stars_filter_spoken, spokenRange(range))
            Row(
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = selected },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                Text(text = stringResource(R.string.maps_badge_stars, range.from.toString()), style = style)
                Text(
                    text = if (range.upperBound == null) {
                        stringResource(R.string.maps_stars_no_limit)
                    } else {
                        stringResource(R.string.maps_badge_stars, range.to.toString())
                    },
                    style = style,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.maps_stars_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { onEvent(MapListEvent.StarsReset) }, enabled = range != StarsRange.All) {
                    Text(text = stringResource(R.string.maps_stars_reset))
                }
            }
        }
    }
}

/** Имена концов («Range start», «Range end») и их значения в звёздах, а не в процентах, читает сам ползунок. */
@Composable
private fun StarsSlider(range: StarsRange, onEvent: (MapListEvent) -> Unit) {
    RangeSlider(
        value = range.from.toFloat()..range.to.toFloat(),
        onValueChange = { onEvent(MapListEvent.StarsChanged(it.start.roundToInt(), it.endInclusive.roundToInt())) },
        valueRange = 0f..StarsRange.Max.toFloat(),
        steps = StarsRange.Max - 1,
        onValueChangeFinished = { onEvent(MapListEvent.StarsApplied) },
        // Штрихов на каждой звезде не видно: они сливаются в пунктир.
        colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
    )
}

@Composable
private fun rangeText(range: StarsRange): String = when {
    range == StarsRange.All -> stringResource(R.string.maps_stars_any)
    range.upperBound == null -> stringResource(R.string.maps_stars_from, range.from)
    else -> stringResource(R.string.maps_stars_range, range.from, range.to)
}

@Composable
private fun spokenRange(range: StarsRange): String = when {
    range == StarsRange.All -> stringResource(R.string.maps_stars_any_spoken)
    range.upperBound == null -> stringResource(R.string.maps_stars_from_spoken, range.from)
    else -> stringResource(R.string.maps_stars_range_spoken, range.from, range.to)
}

@Preview(widthDp = 393)
@Composable
private fun StarsFilterPreview() {
    BlStatsTheme {
        BlStatsBackground {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StarsChip(range = StarsRange.All, expanded = false, onClick = {})
                StarsChip(range = StarsRange(from = 8, to = 10), expanded = true, onClick = {})
                StarsCard(range = StarsRange(from = 8, to = 10), onEvent = {})
            }
        }
    }
}
