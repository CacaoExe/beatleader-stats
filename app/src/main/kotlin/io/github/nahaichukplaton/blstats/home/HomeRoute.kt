package io.github.nahaichukplaton.blstats.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Подключает [HomeViewModel] к [HomeScreen] и превращает события экрана в переходы. */
@Composable
fun HomeRoute(
    onOpenLeaderboard: () -> Unit,
    onOpenFollows: () -> Unit,
    onOpenCompare: () -> Unit,
    onOpenFollowedActivity: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenClans: () -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                HomeEvent.OpenLeaderboard -> onOpenLeaderboard()
                HomeEvent.OpenFollows -> onOpenFollows()
                HomeEvent.OpenCompare -> onOpenCompare()
                HomeEvent.OpenFollowedActivity -> onOpenFollowedActivity()
                HomeEvent.OpenMaps -> onOpenMaps()
                HomeEvent.OpenClans -> onOpenClans()
                HomeEvent.FindPlayer -> onFindPlayer()
            }
        },
        modifier = modifier,
    )
}
