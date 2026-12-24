package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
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
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.pagedRows
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val CapturedFillAlpha = 0.2f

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
    loadingRoom(members, prefix = "members")
}

/** Карты клана в порядке [sort]: строка ведёт в лидерборд карты. */
internal fun LazyListScope.mapRows(
    maps: LazyPagingItems<ClanMap>,
    sort: ClanMapSort,
    onEvent: (ClanEvent) -> Unit,
) {
    pagedRows(
        items = maps,
        prefix = "maps",
        key = { it.leaderboardId },
        emptyTitle = {
            stringResource(
                when (sort) {
                    ClanMapSort.CapturedFirst -> R.string.clan_maps_empty_title
                    ClanMapSort.EasiestToLose -> R.string.clan_maps_to_lose_empty_title
                    ClanMapSort.EasiestToCapture -> R.string.clan_maps_to_capture_empty_title
                },
            )
        },
        emptyDescription = {
            stringResource(
                when (sort) {
                    ClanMapSort.CapturedFirst -> R.string.clan_maps_empty_description
                    ClanMapSort.EasiestToLose -> R.string.clan_maps_to_lose_empty_description
                    ClanMapSort.EasiestToCapture -> R.string.clan_maps_to_capture_empty_description
                },
            )
        },
        skeleton = { shimmer -> ScorePlateSkeleton(shimmer = shimmer) },
        row = { map -> ClanMapRow(map = map, onClick = { onEvent(ClanEvent.OpenMap(map.leaderboardId)) }) },
    )
    loadingRoom(maps, prefix = "maps")
}

/**
 * Пустое место под заглушками первой загрузки. Они короче экрана: без него при смене сортировки или вкладки список
 * подтянулся бы вверх, к шапке клана.
 */
private fun LazyListScope.loadingRoom(items: LazyPagingItems<*>, prefix: String) {
    if (items.itemCount == 0 && items.loadState.refresh is LoadState.Loading) {
        item(key = "$prefix-loading-room", contentType = "loading-room") {
            Spacer(modifier = Modifier.fillParentMaxHeight())
        }
    }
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
                )
            }
        }
    }
}

@Composable
private fun ClanMapRow(map: ClanMap, onClick: () -> Unit) {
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
                ValuesRow {
                    DifficultyBadge(difficulty = map.difficulty)
                    if (map.isCaptured) CapturedBadge()
                }
                ValuesRow {
                    // Захваченная карта — это первое место клана, отдельно его не пишем.
                    if (!map.isCaptured) {
                        Text(
                            text = stringResource(R.string.clan_map_rank_on_map, formatCount(map.rank, locale)),
                            style = numbers,
                            softWrap = false,
                        )
                    }
                    MapPp(pp = map.pp, style = numbers)
                    Text(text = formatAccuracy(map.averageAccuracy, locale), style = numbers, softWrap = false)
                }
            }
        }
    }
}

/** Ряд значений: не поместившееся переносится целиком. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValuesRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun CapturedBadge() {
    val color = BlStatsTheme.extendedColors.positive
    Text(
        text = stringResource(R.string.clan_map_captured),
        modifier = Modifier
            .background(
                color = color.copy(alpha = CapturedFillAlpha).compositeOver(Color.Black),
                shape = RoundedCornerShape(6.dp),
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = color,
        maxLines = 1,
    )
}

/**
 * PP клана на карте либо запас или отставание. Число и слово при нём стоят в ряду отдельно: вместе они на узком
 * экране с крупным шрифтом не помещаются. TalkBack читает их одной фразой.
 */
@Composable
private fun MapPp(pp: ClanMapPp, style: TextStyle) {
    val locale = currentLocale()
    val value = formatDecimal(pp.value, locale)
    val colors = BlStatsTheme.extendedColors
    when {
        pp is ClanMapPp.Total -> Text(
            text = stringResource(DsR.string.ds_pp_value, value),
            style = style,
            color = MaterialTheme.colorScheme.primary,
            softWrap = false,
        )
        // Разница меньше сотой PP: «+0.00pp ahead» ничего не говорит.
        value == formatDecimal(0.0, locale) -> Text(
            text = stringResource(R.string.clan_map_tied),
            style = style,
            softWrap = false,
        )
        pp is ClanMapPp.Lead -> Gap(
            value = stringResource(R.string.clan_map_lead_value, value),
            word = stringResource(R.string.clan_map_ahead),
            spoken = stringResource(R.string.clan_map_lead_spoken, value),
            style = style,
            color = colors.positive,
        )
        else -> Gap(
            value = stringResource(R.string.clan_map_deficit_value, value),
            word = stringResource(R.string.clan_map_behind),
            spoken = stringResource(R.string.clan_map_deficit_spoken, value),
            style = style,
            color = colors.negative,
        )
    }
}

@Composable
private fun Gap(value: String, word: String, spoken: String, style: TextStyle, color: Color) {
    Text(
        text = value,
        modifier = Modifier.semantics { contentDescription = spoken },
        style = style,
        color = color,
        softWrap = false,
    )
    Text(text = word, modifier = Modifier.semantics { hideFromAccessibility() }, style = style, color = color)
}
