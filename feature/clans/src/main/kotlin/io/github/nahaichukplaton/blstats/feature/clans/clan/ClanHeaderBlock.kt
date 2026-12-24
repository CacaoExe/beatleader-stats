package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.ClanTag
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.feature.clans.ClanIcon
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.mapsText
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

internal const val ClanHeaderTag = "clan-header"

private val IconSize = 72.dp
private const val DescriptionCollapsedLines = 6

/** Шапка клана: значок, тег в цвете клана, название, показатели и описание простым текстом со ссылками. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClanHeaderBlock(details: ClanDetails, onOpenLink: (url: String) -> Unit, modifier: Modifier = Modifier) {
    val clan = details.summary
    val locale = currentLocale()
    val description = remember(details.description) { plainDescription(details.description) }
    BlStatsCard(modifier = modifier.fillMaxWidth().testTag(ClanHeaderTag)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ClanIcon(iconUrl = clan.iconUrl, size = IconSize)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ClanTag(tag = clan.tag, color = parseHexColor(clan.color))
                    Text(text = clan.name, style = MaterialTheme.typography.titleLarge)
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Stat(
                    label = stringResource(R.string.clan_stat_rank),
                    value = stringResource(R.string.clan_rank, formatCount(clan.rank, locale)),
                )
                Stat(
                    label = stringResource(R.string.clan_stat_pp),
                    value = stringResource(DsR.string.ds_pp_value, formatDecimal(clan.pp, locale)),
                )
                Stat(
                    label = stringResource(R.string.clan_stat_players),
                    value = formatCount(clan.playersCount, locale),
                )
                Stat(
                    label = stringResource(R.string.clan_stat_accuracy),
                    value = formatAccuracy(clan.averageAccuracy, locale),
                )
                Stat(
                    label = stringResource(R.string.clan_stat_pool),
                    value = formatAccuracy(clan.rankedPoolPercentCaptured, locale),
                )
                Stat(
                    label = stringResource(R.string.clan_stat_maps),
                    value = mapsText(clan.capturedMapsCount),
                )
            }
            if (description.isNotEmpty()) ClanDescriptionText(description, onOpenLink)
        }
    }
}

/**
 * Описание: в свёрнутом виде [DescriptionCollapsedLines] строк, кнопка «Show more» появляется, только если текст
 * не влез. Пока текст свёрнут, адрес, который не виден целиком, не нажимается: по началу `https://discord.gg.…` не
 * понять, чей это сайт. Состояние сбрасывается вместе с текстом описания.
 */
@Composable
private fun ClanDescriptionText(description: String, onOpenLink: (url: String) -> Unit) {
    var expanded by remember(description) { mutableStateOf(false) }
    // Где кончается видимая часть свёрнутого текста; `null` — он виден целиком.
    var collapsedEnd by remember(description) { mutableStateOf<Int?>(null) }
    Column {
        Text(
            text = withLinks(
                description = description,
                visibleEnd = collapsedEnd.takeUnless { expanded } ?: description.length,
                onOpenLink = onOpenLink,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else DescriptionCollapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                if (!expanded) {
                    collapsedEnd = if (layout.hasVisualOverflow) {
                        layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
                    } else {
                        null
                    }
                }
            },
        )
        if (collapsedEnd != null) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(
                    stringResource(
                        if (expanded) R.string.clan_description_show_less else R.string.clan_description_show_more,
                    ),
                )
            }
        }
    }
}

/** Описание со ссылками, которые целиком видны до [visibleEnd]; TalkBack находит их сам, по разметке текста. */
@Composable
private fun withLinks(description: String, visibleEnd: Int, onOpenLink: (url: String) -> Unit): AnnotatedString {
    val currentOnOpenLink by rememberUpdatedState(onOpenLink)
    val color = MaterialTheme.colorScheme.primary
    return remember(description, visibleEnd, color) {
        val styles = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline))
        buildAnnotatedString {
            append(description)
            descriptionLinks(description).filter { it.end <= visibleEnd }.forEach { link ->
                addLink(
                    LinkAnnotation.Clickable(tag = link.url, styles = styles) { currentOnOpenLink(link.url) },
                    start = link.start,
                    end = link.end,
                )
            }
        }
    }
}

/** Подпись и значение, которое нельзя рвать: не помещается в ряд — переносится в целом. TalkBack читает их фразой. */
@Composable
private fun Stat(label: String, value: String) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.titleMedium.tabularNumbers(), softWrap = false)
    }
}
