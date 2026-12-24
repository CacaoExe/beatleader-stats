package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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
import io.github.nahaichukplaton.blstats.core.model.Player
import java.util.Locale

/**
 * Как блок-аватар в `ScoreCardSkeleton`: строка не прыгает, когда заглушка сменяется данными.
 * Общий для [PlayerRow] и [FollowedPlayerRow].
 */
internal val PlayerRowAvatarSize = 56.dp

/**
 * Строка игрока в результатах поиска: аватар, флаг и ник, теги кланов, ранг и PP. В рейтинге страны ([countryRank])
 * первым идёт место в стране, мировое — после PP.
 */
@Composable
internal fun PlayerRow(
    player: Player,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    countryRank: Boolean = false,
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
                PlayerTitle(player)
                PlayerSummary(player = player, countryRank = countryRank)
            }
        }
    }
}

/**
 * Ранг и PP. Каждая часть — отдельный `Text(softWrap = false)`: не помещается — переносится часть целиком, а не
 * режется посреди числа. Вместо неизвестного места тире: см. [rankText].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSummary(player: Player, countryRank: Boolean) {
    val locale = currentLocale()
    val style = MaterialTheme.typography.bodyMedium.tabularNumbers()
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val lead = rankText(if (countryRank) player.countryRank else player.rank, locale)
        Text(
            text = stringResource(R.string.search_player_summary, lead, formatDecimal(player.pp, locale)),
            style = style,
            color = color,
            softWrap = false,
        )
        if (countryRank) {
            Text(
                text = stringResource(R.string.search_player_global_rank, rankText(player.rank, locale)),
                style = style,
                color = color,
                softWrap = false,
            )
        }
    }
}

/** Место в рейтинге. У игроков без PP (конец рейтинга) сервер отдаёт 0: вместо него тире. */
@Composable
private fun rankText(rank: Int, locale: Locale): String =
    if (rank > 0) formatCount(rank, locale) else stringResource(R.string.search_rank_unknown)

/** Флаг, ник и клановые теги; [compact] делает теги меньше для тесных строк. */
@Composable
internal fun PlayerTitle(player: Player, nameColor: Color = Color.Unspecified, compact: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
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
        player.clans.forEach { clan ->
            ClanTag(tag = clan.tag, color = parseHexColor(clan.color), compact = compact)
        }
    }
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
                    PlayerRow(player = player, onClick = {})
                }
            }
        }
    }
}
