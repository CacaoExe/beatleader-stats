package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.SampleClansPreview
import kotlinx.coroutines.flow.flowOf

@Composable
private fun PreviewRanking(
    query: ClanRankingQuery,
    tab: ClanRankingTab = ClanRankingTab.All,
    myClans: List<ClanSummary>? = listOf(SampleClansPreview.summary),
    needsProfile: Boolean = false,
    clans: List<ClanSummary> = SampleClansPreview.ranking,
    refresh: LoadState = LoadState.NotLoading(endOfPaginationReached = true),
) {
    val idle = LoadState.NotLoading(endOfPaginationReached = true)
    BlStatsTheme {
        BlStatsBackground {
            ClanRankingScreen(
                state = ClanRankingUiState(
                    sort = query.sort,
                    query = query.search,
                    tab = tab,
                    myClans = myClans,
                    needsProfile = needsProfile,
                ),
                shown = query,
                clans = flowOf(PagingData.from(clans, LoadStates(refresh, idle, idle))).collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ClanRankingPreview() = PreviewRanking(ClanRankingQuery(ClanSort.Captured))

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ClanRankingAverageRankPreview() = PreviewRanking(ClanRankingQuery(ClanSort.AverageRank))

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ClanRankingNoMatchesPreview() =
    PreviewRanking(ClanRankingQuery(ClanSort.Pp, search = "zzz"), clans = emptyList())

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ClanRankingLoadingPreview() =
    PreviewRanking(ClanRankingQuery(ClanSort.Captured), clans = emptyList(), refresh = LoadState.Loading)

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun MyClansPreview() = PreviewRanking(ClanRankingQuery(ClanSort.Captured), tab = ClanRankingTab.Mine)

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun MyClansLoadingPreview() =
    PreviewRanking(ClanRankingQuery(ClanSort.Pp), tab = ClanRankingTab.Mine, myClans = null)

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun MyClansEmptyPreview() =
    PreviewRanking(ClanRankingQuery(ClanSort.Captured), tab = ClanRankingTab.Mine, myClans = emptyList())

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun MyClansNoProfilePreview() =
    PreviewRanking(ClanRankingQuery(ClanSort.Captured), tab = ClanRankingTab.Mine, myClans = null, needsProfile = true)

@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
private fun ClanRankingLargeFontPreview() = PreviewRanking(ClanRankingQuery(ClanSort.Pp))
