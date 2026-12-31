package io.github.nahaichukplaton.blstats.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Вкладка «Главная»: плитки, которые открывают функции приложения.
 * Плитка сравнения закреплена внизу и показывает имена закреплённой пары, остальные прокручиваются над ней.
 * Пока профиль не закреплён, над плитками стоит [FindProfileCard].
 */
@Composable
fun HomeScreen(state: HomeUiState, onEvent: (HomeEvent) -> Unit, modifier: Modifier = Modifier) {
    val pinned = state.pinnedComparison
    val tiles = listOf(
        HomeTileItem(
            title = stringResource(R.string.home_leaderboard),
            iconRes = R.drawable.ic_home_leaderboard,
            onClick = { onEvent(HomeEvent.OpenLeaderboard) },
        ),
        HomeTileItem(
            title = stringResource(R.string.home_maps),
            iconRes = R.drawable.ic_home_maps,
            onClick = { onEvent(HomeEvent.OpenMaps) },
        ),
        HomeTileItem(
            title = stringResource(R.string.home_clans),
            iconRes = R.drawable.ic_home_clans,
            onClick = { onEvent(HomeEvent.OpenClans) },
        ),
        HomeTileItem(
            title = stringResource(R.string.home_follows),
            iconRes = R.drawable.ic_home_follows,
            onClick = { onEvent(HomeEvent.OpenFollows) },
        ),
        HomeTileItem(
            title = stringResource(R.string.home_followed_activity),
            iconRes = R.drawable.ic_home_followed_activity,
            onClick = { onEvent(HomeEvent.OpenFollowedActivity) },
        ),
    )
    val compare = HomeTileItem(
        title = stringResource(R.string.home_compare),
        iconRes = DsR.drawable.ds_ic_compare,
        subtitle = pinned?.let { stringResource(R.string.home_compare_pinned_names, it.nameA, it.nameB) },
        onClick = { onEvent(HomeEvent.OpenCompare) },
        wide = true,
    )
    HomeTileGrid(
        tiles = tiles,
        modifier = modifier.fillMaxSize(),
        pinned = compare,
        header = if (state.showFindProfile) {
            { FindProfileCard(onFindPlayer = { onEvent(HomeEvent.FindPlayer) }) }
        } else {
            null
        },
    )
}

@Preview
@Composable
private fun HomeScreenPreview() {
    BlStatsTheme {
        BlStatsBackground {
            HomeScreen(state = HomeUiState(), onEvent = {})
        }
    }
}

@Preview
@Composable
private fun HomeScreenFindProfilePreview() {
    BlStatsTheme {
        BlStatsBackground {
            HomeScreen(state = HomeUiState(showFindProfile = true), onEvent = {})
        }
    }
}

@Preview
@Composable
private fun HomeScreenPinnedPreview() {
    BlStatsTheme {
        BlStatsBackground {
            HomeScreen(
                state = HomeUiState(PinnedComparisonLabel(nameA = "Alice", nameB = "Bob")),
                onEvent = {},
            )
        }
    }
}
