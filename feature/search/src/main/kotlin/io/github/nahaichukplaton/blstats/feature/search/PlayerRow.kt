package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.ClanTag
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Player
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Как блок-аватар в `ScoreCardSkeleton`: строка не прыгает, когда заглушка сменяется данными.
 * Общий для [PlayerRow] и [FollowedPlayerRow].
 */
internal val PlayerRowAvatarSize = 56.dp

/** Зазор между ником и тегами под ним и между строками тегов. */
private val TagsLineGap = 4.dp

/**
 * Строка игрока в результатах поиска: аватар, флаг и ник, теги кланов, ранг и PP. В рейтинге страны ([countryRank])
 * первым идёт место в стране, мировое — после PP. [isMe] — строка закреплённого профиля: ник цветом акцента и «You».
 */
@Composable
internal fun PlayerRow(
    player: Player,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    countryRank: Boolean = false,
    isMe: Boolean = false,
) {
    BlStatsCard(onClick = onClick, modifier = modifier, glow = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayerAvatar(
                avatarUrl = player.avatarUrl,
                name = player.name,
                size = PlayerRowAvatarSize,
                decorative = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayerTitle(
                    player = player,
                    nameColor = if (isMe) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    isMe = isMe,
                )
                PlayerSummary(player = player, countryRank = countryRank)
            }
        }
    }
}

/**
 * Ранг и PP, в рейтинге страны ещё мировое место. Не помещается — переносится целая часть, а не режется число.
 * Вместо неизвестного места тире: см. [rankText].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerSummary(player: Player, countryRank: Boolean) {
    val locale = currentLocale()
    val style = MaterialTheme.typography.bodyMedium.tabularNumbers()
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val lead = rankText(if (countryRank) player.countryRank else player.rank, locale)
        RankAndPp(rank = lead, pp = formatDecimal(player.pp, locale), style = style, color = color)
        if (countryRank) {
            Text(
                text = stringResource(R.string.search_player_global_rank, rankText(player.rank, locale)),
                style = style,
                color = color,
            )
        }
    }
}

/**
 * «#12,345 · 1,234.56pp» в одну строку, а если она не помещается (крупный шрифт, узкий экран) — место и PP на разных
 * строках без точки между ними. TalkBack в обоих случаях читает одно и то же.
 */
@Composable
private fun RankAndPp(rank: String, pp: String, style: TextStyle, color: Color) {
    val oneLine = stringResource(R.string.search_player_summary, rank, pp)
    val twoLines = stringResource(R.string.search_player_summary_two_lines, rank, pp)
    val measurer = rememberTextMeasurer(cacheSize = 1)
    BoxWithConstraints {
        val needed = measurer.measure(oneLine, style, softWrap = false).size.width
        Text(
            text = if (needed <= constraints.maxWidth) oneLine else twoLines,
            modifier = Modifier.semantics { text = AnnotatedString(oneLine) },
            style = style,
            color = color,
            softWrap = false,
        )
    }
}

/** Место в рейтинге. У игроков без PP (конец рейтинга) сервер отдаёт 0: вместо него тире. */
@Composable
private fun rankText(rank: Int, locale: Locale): String =
    if (rank > 0) formatCount(rank, locale) else stringResource(R.string.search_rank_unknown)

/**
 * Флаг, ник и клановые теги; [compact] делает теги меньше для тесных строк. Если всё не помещается в одну строку,
 * теги уходят под ник: сокращается он, только когда не помещается сам. С [isMe] перед тегами стоит «You» цветом ника
 * и переносится вместе с ними.
 */
@Composable
internal fun PlayerTitle(
    player: Player,
    nameColor: Color = Color.Unspecified,
    compact: Boolean = false,
    isMe: Boolean = false,
) {
    val spacing = if (compact) 6.dp else 8.dp
    if (player.clans.isEmpty() && !isMe) {
        FlagAndName(player = player, nameColor = nameColor, spacing = spacing)
        return
    }
    Layout(
        content = {
            FlagAndName(player = player, nameColor = nameColor, spacing = spacing)
            TitleTags(clans = player.clans, compact = compact, spacing = spacing) {
                if (isMe) YouLabel(color = nameColor)
            }
        },
    ) { (nameMeasurable, tagsMeasurable), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val name = nameMeasurable.measure(loose)
        // Ширина всех тегов в одну строку: перенесённые теги уже, и их столбик встал бы рядом с коротким ником.
        val tagsWidth = tagsMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        val tags = tagsMeasurable.measure(loose)
        val gap = spacing.roundToPx()
        if (name.width + gap + tagsWidth <= constraints.maxWidth) {
            val height = maxOf(name.height, tags.height)
            layout(name.width + gap + tags.width, height) {
                name.placeRelative(0, Alignment.CenterVertically.align(name.height, height))
                tags.placeRelative(name.width + gap, Alignment.CenterVertically.align(tags.height, height))
            }
        } else {
            val tagsTop = name.height + TagsLineGap.roundToPx()
            layout(maxOf(name.width, tags.width), tagsTop + tags.height) {
                name.placeRelative(0, 0)
                tags.placeRelative(0, tagsTop)
            }
        }
    }
}

@Composable
private fun FlagAndName(player: Player, nameColor: Color, spacing: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        val flag = countryFlagEmoji(player.country)
        if (flag.isNotEmpty()) {
            Text(text = flag, style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = player.name,
            modifier = Modifier.weight(weight = 1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
            color = nameColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TitleTags(clans: List<Clan>, compact: Boolean, spacing: Dp, lead: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(TagsLineGap),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        lead()
        clans.forEach { clan ->
            ClanTag(tag = clan.tag, color = parseHexColor(clan.color), compact = compact)
        }
    }
}

@Composable
private fun YouLabel(color: Color) {
    Text(
        text = stringResource(DsR.string.ds_you),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        softWrap = false,
    )
}

@Preview
@Composable
private fun PlayerRowPreview() {
    BlStatsTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PreviewPlayers.all.forEach { player ->
                    PlayerRow(player = player, onClick = {}, isMe = player == PreviewPlayers.all.first())
                }
            }
        }
    }
}
