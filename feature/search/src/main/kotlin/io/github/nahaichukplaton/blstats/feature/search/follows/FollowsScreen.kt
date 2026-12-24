package io.github.nahaichukplaton.blstats.feature.search.follows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCardSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.feature.search.FollowedPlayerRow
import io.github.nahaichukplaton.blstats.feature.search.R

private const val SkeletonCount = 5
private const val FollowedPlayerType = "followed-player"

/**
 * Экран «Подписки и подписчики» закреплённого профиля.
 *
 * @param onPlayerClick открыть профиль игрока с этим ID.
 * @param onFindPlayer перейти к поиску, чтобы выбрать игрока для закрепления.
 */
@Composable
fun FollowsRoute(
    onPlayerClick: (playerId: String) -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FollowsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FollowsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onPlayerClick = onPlayerClick,
        onFindPlayer = onFindPlayer,
        modifier = modifier,
    )
}

@Composable
fun FollowsScreen(
    state: FollowsUiState,
    onEvent: (FollowsEvent) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TabSwitch(
            tab = state.tab,
            onTabSelected = { onEvent(FollowsEvent.TabSelected(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        when (val list = state.visible) {
            FollowsList.NoProfile -> NoProfileState(
                description = stringResource(R.string.follows_no_profile_description),
                onFindPlayer = onFindPlayer,
            )
            FollowsList.Loading -> LoadingList()
            is FollowsList.Loaded -> if (list.players.isEmpty()) {
                EmptyState(
                    title = stringResource(
                        when (state.tab) {
                            FollowsTab.Following -> R.string.follows_empty_following
                            FollowsTab.Followers -> R.string.follows_empty_followers
                        },
                    ),
                )
            } else {
                PlayerList(players = list.players, onPlayerClick = onPlayerClick)
            }
            is FollowsList.Failed -> ErrorState(
                error = list.error,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                onRetry = { onEvent(FollowsEvent.Retry) },
            )
        }
    }
}

@Composable
private fun TabSwitch(tab: FollowsTab, onTabSelected: (FollowsTab) -> Unit, modifier: Modifier = Modifier) {
    BlStatsSegmentedSwitch(
        options = FollowsTab.entries,
        selected = tab,
        label = {
            stringResource(
                when (it) {
                    FollowsTab.Following -> R.string.follows_tab_following
                    FollowsTab.Followers -> R.string.follows_tab_followers
                },
            )
        },
        onSelect = onTabSelected,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun PlayerList(players: List<FollowedPlayer>, onPlayerClick: (playerId: String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = players, key = { "follow:${it.id}" }, contentType = { FollowedPlayerType }) { player ->
            FollowedPlayerRow(
                player = player,
                onClick = { onPlayerClick(player.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Шиммер создаётся только здесь: его бесконечная анимация нужна, пока на экране заглушки. */
@Composable
private fun LoadingList() {
    SkeletonList(count = SkeletonCount, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { shimmer ->
        ScoreCardSkeleton(shimmer = shimmer)
    }
}
