package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCardSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScorePlateSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.pagedRows
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Участники клана: строка ведёт в профиль игрока. */
internal fun LazyListScope.memberRows(members: LazyPagingItems<Player>, onEvent: (ClanEvent) -> Unit) {
    pagedRows(
        items = members,
        prefix = "members",
        key = { it.id },
        emptyTitle = { stringResource(R.string.clan_members_empty_title) },
        emptyDescription = { stringResource(R.string.clan_members_empty_description) },
        skeleton = { shimmer -> ScoreCardSkeleton(shimmer = shimmer) },
        row = { player -> MemberRow(player = player, onClick = { onEvent(ClanEvent.OpenPlayer(player.id)) }) },
    )
}

/** Захваченные карты: строка ведёт в лидерборд карты. */
internal fun LazyListScope.capturedMapRows(maps: LazyPagingItems<ClanMap>, onEvent: (ClanEvent) -> Unit) {
    pagedRows(
        items = maps,
        prefix = "maps",
        key = { it.leaderboardId },
        emptyTitle = { stringResource(R.string.clan_maps_empty_title) },
        emptyDescription = { stringResource(R.string.clan_maps_empty_description) },
        skeleton = { shimmer -> ScorePlateSkeleton(shimmer = shimmer) },
        row = { map -> CapturedMapRow(map = map, onClick = { onEvent(ClanEvent.OpenMap(map.leaderboardId)) }) },
    )
}

@Composable
private fun MemberRow(player: Player, onClick: () -> Unit) {
    val locale = currentLocale()
    BlStatsCard(onClick = onClick, glow = true) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayerAvatar(avatarUrl = player.avatarUrl, name = player.name, size = 48.dp, decorative = true)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val flag = countryFlagEmoji(player.country)
                Text(
                    text = if (flag.isEmpty()) player.name else "$flag ${player.name}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.clan_player_summary,
                        formatCount(player.rank, locale),
                        formatDecimal(player.pp, locale),
                    ),
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CapturedMapRow(map: ClanMap, onClick: () -> Unit) {
    val locale = currentLocale()
    val numbers = MaterialTheme.typography.labelMedium.tabularNumbers()
    BlStatsCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MapCover(coverUrl = map.map.coverUrl, mapName = map.map.name, size = 56.dp, decorative = true)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = map.map.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    DifficultyBadge(difficulty = map.difficulty)
                    Text(
                        text = stringResource(R.string.clan_map_rank_on_map, formatCount(map.rank, locale)),
                        style = numbers,
                        softWrap = false,
                    )
                    // Запас и отставание — не PP клана на карте, поэтому как PP их не показываем.
                    (map.pp as? ClanMapPp.Total)?.let { pp ->
                        Text(
                            text = stringResource(DsR.string.ds_pp_value, formatDecimal(pp.value, locale)),
                            style = numbers,
                            color = MaterialTheme.colorScheme.primary,
                            softWrap = false,
                        )
                    }
                    Text(text = formatAccuracy(map.averageAccuracy, locale), style = numbers, softWrap = false)
                }
            }
        }
    }
}
