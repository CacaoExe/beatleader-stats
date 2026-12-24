package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.ClanTag
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.ClanIcon
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.mapsText
import io.github.nahaichukplaton.blstats.feature.clans.playersText
import kotlin.math.roundToInt
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** С этого масштаба шрифта номер стоит над названием: в своём столбце он не оставил бы места значениям. */
private const val StackedNumberFontScale = 1.5f

/** Самый широкий номер: кланов чуть больше двух с половиной тысяч, а цифры в столбце одной ширины. */
private const val WidestNumber = 9999

/**
 * Ширина столбца номера, общая для всех строк: иначе «#1,235» сдвигал бы значок относительно «#3». Считается один раз
 * на экран и растёт вместе со шрифтом.
 */
@Composable
internal fun rememberNumberWidth(): Dp {
    val text = numberText(WidestNumber)
    val style = numberStyle()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, measurer, density) {
        with(density) { measurer.measure(text, style, softWrap = false).size.width.toDp() }
    }
}

/**
 * Клан в рейтинге: число игроков и значение, по которому список отсортирован.
 *
 * @param number место в списке; `null` — номера нет.
 * @param numberWidth ширина столбца номера, см. [rememberNumberWidth]; без номера он остаётся пустым, чтобы значки
 * всех строк экрана стояли на одной вертикали. `null` — столбца нет: номеров нет ни у одной строки.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClanRankingRow(clan: ClanSummary, sort: ClanSort, number: Int?, numberWidth: Dp?, onClick: () -> Unit) {
    val spoken = spokenRow(clan = clan, sort = sort, number = number)
    val stackNumber = LocalDensity.current.fontScale >= StackedNumberFontScale
    BlStatsCard(modifier = Modifier.semantics { contentDescription = spoken }, onClick = onClick, glow = true) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (numberWidth != null && !stackNumber) {
                Box(modifier = Modifier.widthIn(min = numberWidth)) { if (number != null) RowNumber(number) }
            }
            ClanIcon(iconUrl = clan.iconUrl, size = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (number != null && stackNumber) RowNumber(number)
                    ClanTag(tag = clan.tag, color = parseHexColor(clan.color))
                    Text(
                        text = clan.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    RowValue(text = sortValue(clan, sort), highlighted = sort != ClanSort.Players)
                    RowValue(text = playersText(clan.playersCount), highlighted = sort == ClanSort.Players)
                }
            }
        }
    }
}

@Composable
private fun numberText(number: Int): String = stringResource(R.string.clan_rank, formatCount(number, currentLocale()))

@Composable
private fun numberStyle(): TextStyle = MaterialTheme.typography.titleSmall.tabularNumbers()

@Composable
private fun RowNumber(number: Int) {
    Text(text = numberText(number), style = numberStyle(), softWrap = false)
}

/** @param highlighted по этому значению отсортирован список. */
@Composable
private fun RowValue(text: String, highlighted: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        softWrap = false,
    )
}

/** Значение сортировки. Число игроков в строке есть всегда, поэтому при [ClanSort.Players] рядом стоит PP. */
@Composable
private fun sortValue(clan: ClanSummary, sort: ClanSort): String {
    val locale = currentLocale()
    return when (sort) {
        ClanSort.Captured -> mapsText(clan.capturedMapsCount)
        ClanSort.Pp, ClanSort.Players -> stringResource(DsR.string.ds_pp_value, formatDecimal(clan.pp, locale))
        ClanSort.Accuracy -> formatAccuracy(clan.averageAccuracy, locale)
        ClanSort.AverageRank ->
            stringResource(R.string.clans_average_rank, formatCount(clan.averageRank.roundToInt(), locale))
    }
}

/** Строка целиком для TalkBack: голые «#3», «321 maps» и «avg #1,234» на слух непонятны. */
@Composable
private fun spokenRow(clan: ClanSummary, sort: ClanSort, number: Int?): String {
    val locale = currentLocale()
    val value = when (sort) {
        ClanSort.Captured -> stringResource(R.string.clans_spoken_captured, formatCount(clan.capturedMapsCount, locale))
        ClanSort.Accuracy -> stringResource(R.string.clans_spoken_accuracy, sortValue(clan, sort))
        ClanSort.AverageRank ->
            stringResource(R.string.clans_spoken_average_rank, formatCount(clan.averageRank.roundToInt(), locale))
        ClanSort.Pp, ClanSort.Players -> sortValue(clan, sort)
    }
    return listOfNotNull(
        number?.let { stringResource(R.string.clans_spoken_place, formatCount(it, locale)) },
        clan.name,
        clan.tag,
        value,
        playersText(clan.playersCount),
    ).joinToString()
}
