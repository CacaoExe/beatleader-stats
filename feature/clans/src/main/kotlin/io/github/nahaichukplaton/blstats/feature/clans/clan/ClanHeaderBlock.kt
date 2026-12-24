package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.ClanIcon
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.mapsText
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

internal const val ClanHeaderTag = "clan-header"

private val IconSize = 72.dp
private val LineInset = 2.dp
private const val DescriptionCollapsedLines = 6
private const val PlaceholderDescriptionLines = 2

/** Клан с обычными числами: по нему заглушка шапки узнаёт, сколько места займут показатели. */
private val TypicalClan = ClanSummary(
    id = 0,
    tag = "CLAN",
    name = "",
    color = null,
    iconUrl = null,
    rank = 100,
    pp = 100_000.0,
    playersCount = 100,
    averageAccuracy = 0.95,
    capturedMapsCount = 100,
    rankedPoolPercentCaptured = 0.1,
    averageRank = 0.0,
)

/** Шапка клана: значок, тег в цвете клана, название, показатели и описание простым текстом со ссылками. */
@Composable
internal fun ClanHeaderBlock(details: ClanDetails, onOpenLink: (url: String) -> Unit, modifier: Modifier = Modifier) {
    val clan = details.summary
    val description = remember(details.description) { plainDescription(details.description) }
    HeaderFrame(
        clan = clan,
        modifier = modifier.testTag(ClanHeaderTag),
        icon = { ClanIcon(iconUrl = clan.iconUrl, size = IconSize) },
        title = {
            ClanTag(tag = clan.tag, color = parseHexColor(clan.color))
            Text(text = clan.name, style = MaterialTheme.typography.titleLarge)
        },
        stat = { label, value -> Stat(label, value) },
    ) {
        if (description.isNotEmpty()) ClanDescriptionText(description, onOpenLink)
    }
}

/** Заглушка на месте [ClanHeaderBlock]: те же блоки и описание в [PlaceholderDescriptionLines] строки. */
@Composable
internal fun ClanHeaderPlaceholder(modifier: Modifier = Modifier) {
    val shimmer = rememberShimmer()
    val loading = stringResource(R.string.clan_loading)
    HeaderFrame(
        clan = TypicalClan,
        modifier = modifier.clearAndSetSemantics { contentDescription = loading },
        icon = { ShimmerBox(modifier = Modifier.size(IconSize), shimmer = shimmer) },
        title = {
            SizedPlaceholder(shimmer = shimmer) { ClanTag(tag = TypicalClan.tag, color = null) }
            SizedPlaceholder(shimmer = shimmer, modifier = Modifier.fillMaxWidth(), inset = LineInset) {
                Text(text = " ", style = MaterialTheme.typography.titleLarge)
            }
        },
        stat = { label, value -> SizedPlaceholder(shimmer = shimmer) { Stat(label, value) } },
    ) {
        Column {
            repeat(PlaceholderDescriptionLines) {
                SizedPlaceholder(shimmer = shimmer, modifier = Modifier.fillMaxWidth(), inset = LineInset) {
                    Text(text = " ", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Раскладка шапки, общая для готовой и заглушки; [stat] рисует один показатель [clan]. */
@Suppress("LongParameterList") // Каждый параметр — своя часть шапки.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderFrame(
    clan: ClanSummary,
    icon: @Composable () -> Unit,
    title: @Composable () -> Unit,
    stat: @Composable (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
    description: @Composable () -> Unit,
) {
    val locale = currentLocale()
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon()
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { title() }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stat(
                    stringResource(R.string.clan_stat_rank),
                    stringResource(R.string.clan_rank, formatCount(clan.rank, locale)),
                )
                stat(
                    stringResource(R.string.clan_stat_pp),
                    stringResource(DsR.string.ds_pp_value, formatDecimal(clan.pp, locale)),
                )
                stat(stringResource(R.string.clan_stat_players), formatCount(clan.playersCount, locale))
                stat(stringResource(R.string.clan_stat_accuracy), formatAccuracy(clan.averageAccuracy, locale))
                stat(stringResource(R.string.clan_stat_pool), formatAccuracy(clan.rankedPoolPercentCaptured, locale))
                stat(stringResource(R.string.clan_stat_maps), mapsText(clan.capturedMapsCount))
            }
            description()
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
