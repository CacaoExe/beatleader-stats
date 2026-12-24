package io.github.nahaichukplaton.blstats.feature.search.follows

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.search.PreviewPlayers

@Composable
private fun FollowsScreenPreview(state: FollowsUiState) {
    BlStatsTheme {
        Surface {
            FollowsScreen(state = state, onEvent = {}, onPlayerClick = {}, onFindPlayer = {})
        }
    }
}

@Preview(name = "Following")
@Composable
private fun FollowsScreenLoadedPreview() {
    FollowsScreenPreview(FollowsUiState(following = FollowsList.Loaded(PreviewPlayers.following)))
}

@Preview(name = "Followers")
@Composable
private fun FollowsScreenFollowersPreview() {
    FollowsScreenPreview(
        FollowsUiState(tab = FollowsTab.Followers, followers = FollowsList.Loaded(PreviewPlayers.following)),
    )
}

@Preview(name = "No profile")
@Composable
private fun FollowsScreenNoProfilePreview() {
    FollowsScreenPreview(FollowsUiState(following = FollowsList.NoProfile, followers = FollowsList.NoProfile))
}

@Preview(name = "Error")
@Composable
private fun FollowsScreenFailedPreview() {
    FollowsScreenPreview(FollowsUiState(following = FollowsList.Failed(DataError.Network)))
}
