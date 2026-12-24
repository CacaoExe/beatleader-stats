@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError

@Composable
private fun SearchScreenPreview(state: SearchUiState) {
    BlStatsTheme {
        Surface {
            SearchScreen(state = state, onEvent = {}, onPlayerClick = {})
        }
    }
}

@Preview(name = "Results")
@Composable
private fun SearchScreenLoadedPreview() {
    SearchScreenPreview(SearchUiState(query = "pla", results = SearchResults.Loaded(PreviewPlayers.all)))
}

@Preview(name = "Idle")
@Composable
private fun SearchScreenIdlePreview() {
    SearchScreenPreview(SearchUiState())
}

@Preview(name = "Top players only")
@Composable
private fun SearchScreenTopPlayersPreview() {
    SearchScreenPreview(
        SearchUiState(
            following = FollowingSuggestions.NoProfile,
            topPlayers = TopPlayers.Loaded(PreviewPlayers.all),
        ),
    )
}

@Preview(name = "Following")
@Composable
private fun SearchScreenFollowingPreview() {
    SearchScreenPreview(
        SearchUiState(
            following = FollowingSuggestions.Loaded(PreviewPlayers.following),
            topPlayers = TopPlayers.Loaded(PreviewPlayers.all),
        ),
    )
}

@Preview(name = "Following failed")
@Composable
private fun SearchScreenFollowingFailedPreview() {
    SearchScreenPreview(
        SearchUiState(
            following = FollowingSuggestions.Failed(DataError.Network),
            topPlayers = TopPlayers.Loaded(PreviewPlayers.all),
        ),
    )
}

@Preview(name = "Suggestions failed")
@Composable
private fun SearchScreenSuggestionsFailedPreview() {
    SearchScreenPreview(
        SearchUiState(
            following = FollowingSuggestions.Failed(DataError.Network),
            topPlayers = TopPlayers.Failed(DataError.Network),
        ),
    )
}

@Preview(name = "Loading")
@Composable
private fun SearchScreenLoadingPreview() {
    SearchScreenPreview(SearchUiState(query = "pla", results = SearchResults.Loading))
}

@Preview(name = "Empty")
@Composable
private fun SearchScreenEmptyPreview() {
    SearchScreenPreview(SearchUiState(query = "nobody", results = SearchResults.Empty("nobody")))
}

@Preview(name = "Error")
@Composable
private fun SearchScreenErrorPreview() {
    SearchScreenPreview(SearchUiState(query = "pla", results = SearchResults.Failed(DataError.Network)))
}

@Preview(name = "Leaderboard, country")
@Composable
private fun SearchScreenCountryPreview() {
    SearchScreenPreview(
        SearchUiState(
            following = FollowingSuggestions.Hidden,
            topPlayers = TopPlayers.Loaded(PreviewPlayers.all),
            myCountry = "UA",
            rankingScope = RankingScope.Country,
            page = 2,
            pageCount = 172,
        ),
    )
}

@Preview(name = "Leaderboard, page failed")
@Composable
private fun SearchScreenPageFailedPreview() {
    SearchScreenPreview(
        SearchUiState(
            following = FollowingSuggestions.Hidden,
            topPlayers = TopPlayers.Failed(DataError.Network),
            page = 2,
            pageCount = 6_687,
        ),
    )
}
