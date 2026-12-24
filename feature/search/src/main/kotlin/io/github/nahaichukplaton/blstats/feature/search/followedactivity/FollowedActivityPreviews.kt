package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.search.PreviewPlayers

@Composable
private fun FollowedActivityPreview(state: FollowedActivityUiState) {
    BlStatsTheme {
        Surface {
            FollowedActivityScreen(
                state = state,
                onEvent = {},
                onPlayerClick = {},
                onScoreClick = {},
                onFindPlayer = {},
            )
        }
    }
}

private val owner = FollowedOwner.Pinned(PreviewPlayers.all.first().id)
private val loadedScores = FollowedTabState(items = PreviewFollowedActivity.feed, hasRefreshed = true)
private val loadedRanking = FollowedTabState(items = PreviewPlayers.all, hasRefreshed = true)

@Preview(name = "Scores")
@Composable
private fun ScoresPreview() {
    FollowedActivityPreview(FollowedActivityUiState(owner = owner, scores = loadedScores))
}

@Preview(name = "Scores loading")
@Composable
private fun ScoresLoadingPreview() {
    val progress = FollowedLoadProgress(loaded = 3, failed = 1, total = 8)
    val loading = loadedScores.copy(isLoading = true, progress = progress)
    FollowedActivityPreview(FollowedActivityUiState(owner = owner, scores = loading))
}

@Preview(name = "Scores skeleton")
@Composable
private fun ScoresSkeletonPreview() {
    val skeleton = FollowedTabState<FollowedScore>(isLoading = true)
    FollowedActivityPreview(FollowedActivityUiState(owner = owner, scores = skeleton))
}

@Preview(name = "Ranking")
@Composable
private fun RankingPreview() {
    FollowedActivityPreview(
        FollowedActivityUiState(owner = owner, tab = FollowedActivityTab.Ranking, ranking = loadedRanking),
    )
}

@Preview(name = "No profile")
@Composable
private fun NoProfilePreview() {
    FollowedActivityPreview(FollowedActivityUiState(owner = FollowedOwner.NotPinned))
}

@Preview(name = "Error")
@Composable
private fun ErrorPreview() {
    val failed = FollowedTabState<FollowedScore>(
        hasRefreshed = true,
        error = DataError.Network,
    )
    FollowedActivityPreview(FollowedActivityUiState(owner = owner, scores = failed))
}
