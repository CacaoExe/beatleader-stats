package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScorePlateSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.missesText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.feature.scores.R
import io.github.nahaichukplaton.blstats.feature.scores.format.rankNumber
import io.github.nahaichukplaton.blstats.feature.scores.list.AppendError
import io.github.nahaichukplaton.blstats.feature.scores.list.AppendLoading
import io.github.nahaichukplaton.blstats.feature.scores.list.SkeletonCount
import io.github.nahaichukplaton.blstats.feature.scores.list.toDataError
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

internal const val MapLeaderboardHeaderTag = "map-leaderboard-header"
internal const val MyEntryTag = "map-leaderboard-my-entry"
internal const val YourPlaceTag = "map-leaderboard-your-place"

private const val HighlightAlpha = 0.22f
private const val CoverSize = 96

private val AvatarSize = 40.dp

/** Цель нажатия шире аватара на 4 dp с каждой стороны: это поле лежит в зазорах строки и её не растягивает. */
private val AvatarTouchSize = 48.dp

/**
 * Экран лидерборда карты.
 *
 * @param onOpenPlayer открыть профиль игрока.
 * @param onOpenScore открыть детали скора.
 */
@Composable
fun MapLeaderboardRoute(
    onOpenPlayer: (playerId: String) -> Unit,
    onOpenScore: (scoreId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MapLeaderboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val entries = viewModel.entries.collectAsLazyPagingItems()

    MapLeaderboardScreen(
        state = state,
        entries = entries,
        onEvent = { event ->
            when (event) {
                is MapLeaderboardEvent.OpenPlayer -> onOpenPlayer(event.playerId)
                is MapLeaderboardEvent.OpenScore -> onOpenScore(event.scoreId)
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun MapLeaderboardScreen(
    state: MapLeaderboardUiState,
    entries: LazyPagingItems<LeaderboardEntry>,
    onEvent: (MapLeaderboardEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val header = state.header
    if (header is LeaderboardHeader.Failed) {
        ErrorState(
            error = header.error,
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            onRetry = { onEvent(MapLeaderboardEvent.Retry) },
        )
        return
    }
    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header", contentType = "header") { HeaderBlock(header, state.activeCountry) }
            if (state.showsScopeSwitch) {
                item(key = "scope", contentType = "scope") {
                    ScopeSwitch(state = state, onSelect = { onEvent(MapLeaderboardEvent.ScopeSelected(it)) })
                }
            }
            entryItems(state = state, entries = entries, onEvent = onEvent)
        }
        state.yourPlace?.let { score ->
            YourPlaceRow(score = score, onClick = { onEvent(MapLeaderboardEvent.OpenScore(score.id)) })
        }
    }
}

@Composable
private fun HeaderBlock(header: LeaderboardHeader, activeCountry: String?) {
    when (header) {
        is LeaderboardHeader.Loaded -> MapHeader(header.leaderboard, header.playsFor(activeCountry))
        else -> {
            val shimmer = rememberShimmer()
            val description = stringResource(R.string.board_header_loading)
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CoverSize.dp)
                    .clearAndSetSemantics { contentDescription = description },
                shimmer = shimmer,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapHeader(leaderboard: MapLeaderboard, plays: Int?) {
    val map = leaderboard.map
    Row(
        modifier = Modifier.fillMaxWidth().testTag(MapLeaderboardHeaderTag),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MapCover(coverUrl = map.coverUrl, mapName = map.name, size = CoverSize.dp, decorative = true)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = map.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(DsR.string.ds_map_credits, map.author, map.mapper),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                DifficultyBadge(difficulty = leaderboard.difficulty)
                if (plays != null) {
                    Text(
                        text = stringResource(R.string.board_plays, formatCount(plays, currentLocale())),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopeSwitch(state: MapLeaderboardUiState, onSelect: (LeaderboardScope) -> Unit) {
    val country = state.country.orEmpty()
    BlStatsSegmentedSwitch(
        options = LeaderboardScope.entries,
        selected = state.scope,
        label = {
            when (it) {
                LeaderboardScope.Global -> stringResource(DsR.string.ds_scope_global)
                LeaderboardScope.Country ->
                    stringResource(R.string.board_scope_country, countryFlagEmoji(country), country.uppercase())
            }
        },
        onSelect = onSelect,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun LazyListScope.entryItems(
    state: MapLeaderboardUiState,
    entries: LazyPagingItems<LeaderboardEntry>,
    onEvent: (MapLeaderboardEvent) -> Unit,
) {
    val refresh = entries.loadState.refresh
    when {
        entries.itemCount > 0 -> {
            items(
                count = entries.itemCount,
                key = entries.itemKey { it.scoreId },
                contentType = entries.itemContentType { "entry" },
            ) { index ->
                val entry = entries[index]
                if (entry != null) {
                    EntryRow(
                        entry = entry,
                        mine = entry.player.id == state.myPlayerId,
                        onOpenScore = { onEvent(MapLeaderboardEvent.OpenScore(entry.scoreId)) },
                        onOpenPlayer = { onEvent(MapLeaderboardEvent.OpenPlayer(entry.player.id)) },
                    )
                } else {
                    ScorePlateSkeleton()
                }
            }
            when (val append = entries.loadState.append) {
                is LoadState.Loading -> item(key = "append-loading", contentType = "append") { AppendLoading() }
                is LoadState.Error -> item(key = "append-error", contentType = "append") {
                    AppendError(error = append.error.toDataError(), onRetry = entries::retry)
                }
                is LoadState.NotLoading -> Unit
            }
        }
        refresh is LoadState.Loading -> item(key = "loading", contentType = "loading") {
            SkeletonList(
                count = SkeletonCount,
                contentDescription = stringResource(R.string.board_loading),
            ) { shimmer ->
                ScorePlateSkeleton(shimmer = shimmer)
            }
        }
        refresh is LoadState.Error -> item(key = "error", contentType = "error") {
            ErrorState(error = refresh.error.toDataError(), onRetry = entries::retry)
        }
        else -> item(key = "empty", contentType = "empty") {
            EmptyState(
                title = stringResource(R.string.board_empty_title),
                description = stringResource(
                    if (state.activeCountry != null) R.string.board_empty_country else R.string.board_empty,
                ),
            )
        }
    }
}

/** Строка результата: нажатие открывает скор, нажатие на аватар — профиль игрока. */
@Composable
private fun EntryRow(
    entry: LeaderboardEntry,
    mine: Boolean,
    onOpenScore: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val locale = currentLocale()
    val you = stringResource(DsR.string.ds_you)
    val highlight = if (mine) {
        Modifier.background(BlStatsTheme.palette.accentStart.copy(alpha = HighlightAlpha)).testTag(MyEntryTag)
    } else {
        Modifier
    }
    val openScore = stringResource(R.string.board_open_score)
    // Действие `null`: подпись дополняет нажатие самой карточки, а не заменяет его.
    BlStatsCard(
        onClick = onOpenScore,
        modifier = Modifier.semantics { onClick(label = openScore, action = null) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(highlight)
                .semantics { if (mine) stateDescription = you }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.score_rank_value, rankNumber(entry.rank, locale)),
                modifier = Modifier.defaultMinSize(minWidth = 44.dp),
                style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                softWrap = false,
            )
            AvatarButton(player = entry.player, onClick = onOpenPlayer)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val flag = countryFlagEmoji(entry.player.country)
                Text(
                    text = if (flag.isEmpty()) entry.player.name else "$flag ${entry.player.name}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                EntryNumbers(entry)
            }
        }
    }
}

/** Аватар с отдельным нажатием: в строке занимает [AvatarSize], нажимается на [AvatarTouchSize]. */
@Composable
private fun AvatarButton(player: Player, onClick: () -> Unit) {
    val description = stringResource(R.string.board_open_profile, player.name)
    Box(
        modifier = Modifier
            .size(AvatarSize)
            .requiredSize(AvatarTouchSize)
            // По кругу не обрезаем: углы цели ушли бы строке и открывали бы скор.
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = AvatarTouchSize / 2),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PlayerAvatar(avatarUrl = player.avatarUrl, name = player.name, size = AvatarSize, decorative = true)
    }
}

/** Значения, которые нельзя рвать, лежат отдельными `Text(softWrap = false)`: не помещаются — переносятся целиком. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryNumbers(entry: LeaderboardEntry) {
    val locale = currentLocale()
    val numbers = MaterialTheme.typography.labelMedium.tabularNumbers()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = formatAccuracy(entry.accuracy, locale), style = numbers, softWrap = false)
        if (entry.pp > 0) {
            Text(
                text = stringResource(DsR.string.ds_pp_value, formatDecimal(entry.pp, locale)),
                style = numbers,
                color = MaterialTheme.colorScheme.primary,
                softWrap = false,
            )
        }
        if (entry.fullCombo) {
            Text(
                text = stringResource(DsR.string.ds_full_combo),
                style = numbers,
                color = BlStatsTheme.extendedColors.positive,
                softWrap = false,
            )
        } else {
            Text(
                text = missesText(entry.missedNotes + entry.badCuts),
                style = numbers,
                color = BlStatsTheme.extendedColors.negative,
                softWrap = false,
            )
        }
    }
}

/** Строка «Your place» под списком: место, точность и PP моего скора; нажатие открывает его детали. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YourPlaceRow(score: Score, onClick: () -> Unit) {
    val locale = currentLocale()
    val numbers = MaterialTheme.typography.titleSmall.tabularNumbers()
    BlStatsCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag(YourPlaceTag),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.board_your_place),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = false,
            )
            Text(
                text = stringResource(R.string.score_rank_value, rankNumber(score.rank, locale)),
                style = numbers,
                softWrap = false,
            )
            Text(text = formatAccuracy(score.accuracy, locale), style = numbers, softWrap = false)
            if (score.pp > 0) {
                Text(
                    text = stringResource(DsR.string.ds_pp_value, formatDecimal(score.pp, locale)),
                    style = numbers,
                    color = MaterialTheme.colorScheme.primary,
                    softWrap = false,
                )
            }
        }
    }
}
