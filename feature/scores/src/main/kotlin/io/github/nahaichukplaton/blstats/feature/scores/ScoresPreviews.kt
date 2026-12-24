package io.github.nahaichukplaton.blstats.feature.scores

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.feature.scores.board.LeaderboardHeader
import io.github.nahaichukplaton.blstats.feature.scores.board.MapLeaderboardScreen
import io.github.nahaichukplaton.blstats.feature.scores.board.MapLeaderboardUiState
import io.github.nahaichukplaton.blstats.feature.scores.details.PlayerState
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreDetailsScreen
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreDetailsUiState
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreState
import io.github.nahaichukplaton.blstats.feature.scores.details.StatsState
import io.github.nahaichukplaton.blstats.feature.scores.list.ScoresUiState
import io.github.nahaichukplaton.blstats.feature.scores.list.scoresSectionItems
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

private object PreviewScores {
    private val map = MapInfo(
        hash = "cecc89118b3a75ea7d65ceff5949b3ef19fea716",
        name = "Empires",
        subName = "",
        author = "The Electric Swing Circus",
        mapper = "Nixie.Korten",
        coverUrl = null,
        bpm = 120.0,
        duration = 173.seconds,
    )

    val ranked = Score(
        id = 1L,
        playerId = "76561190000000001",
        leaderboardId = "1a0b691",
        map = map,
        difficulty = MapDifficulty(difficulty = Difficulty.ExpertPlus, mode = "Standard", stars = 9.87, ranked = true),
        accuracy = 0.9642,
        pp = 412.35,
        rank = 12,
        modifiers = listOf("FS", "PM"),
        missedNotes = 0,
        badCuts = 0,
        fullCombo = true,
        maxCombo = 1024,
        baseScore = 1_163_520,
        modifiedScore = 1_163_520,
        bombCuts = 0,
        wallsHit = 0,
        pauses = 0,
        postedAt = Instant.parse("2026-11-01T12:00:00Z"),
        hasReplay = true,
    )

    val unranked = ranked.copy(
        id = 2L,
        map = map.copy(name = "A Very Long Song Title That Does Not Fit Into One Line"),
        difficulty = MapDifficulty(difficulty = Difficulty.Hard, mode = "Standard", stars = null, ranked = false),
        accuracy = 0.8731,
        pp = 0.0,
        modifiers = emptyList(),
        missedNotes = 3,
        badCuts = 1,
        fullCombo = false,
        pauses = 2,
    )

    private val hand = HandStats(
        averageCut = 105.9,
        misses = 0,
        badCuts = 0,
        bombCuts = 0,
        timing = 0.03,
        preswing = 1.2,
        postswing = 1.2,
    )

    val stats = ScoreStats(
        left = hand,
        right = hand.copy(averageCut = 107.9),
        gridAccuracy = emptyList(),
        fcAccuracy = 0.9712,
        accuracyGraph = emptyList(),
        maxCombo = 1024,
        pauseCount = 0,
        pauseDuration = 0.seconds,
        won = true,
        failTime = null,
    )
}

@Preview(name = "Scores")
@Composable
private fun ScoresScreenPreview() {
    BlStatsTheme {
        Surface {
            val scores = flowOf(PagingData.from(listOf(PreviewScores.ranked, PreviewScores.unranked)))
                .collectAsLazyPagingItems()
            LazyColumn {
                scoresSectionItems(
                    state = ScoresUiState(sort = ScoreSort.Top),
                    scores = scores,
                    onEvent = {},
                    onScoreClick = {},
                )
            }
        }
    }
}

@Preview(name = "Details")
@Composable
private fun ScoreDetailsPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(
                    score = ScoreState.Loaded(PreviewScores.ranked),
                    stats = StatsState.Loaded(PreviewScores.stats),
                    player = PlayerState.Loaded(previewPlayer),
                ),
                onEvent = {},
            )
        }
    }
}

@Preview(name = "Details, unranked with stats, no fc accuracy")
@Composable
private fun ScoreDetailsNoFcAccuracyPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(
                    score = ScoreState.Loaded(PreviewScores.unranked),
                    stats = StatsState.Loaded(PreviewScores.stats.copy(fcAccuracy = 0.0)),
                    player = PlayerState.Loaded(previewPlayer),
                ),
                onEvent = {},
            )
        }
    }
}

@Preview(name = "Details, ranked with stats, large font", fontScale = 2f)
@Composable
private fun ScoreDetailsStatsLargeFontPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(
                    score = ScoreState.Loaded(PreviewScores.ranked),
                    stats = StatsState.Loaded(PreviewScores.stats),
                    player = PlayerState.Loaded(previewPlayer),
                ),
                onEvent = {},
            )
        }
    }
}

@Preview(name = "Details, unranked without stats")
@Composable
private fun ScoreDetailsUnrankedPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(
                    score = ScoreState.Loaded(PreviewScores.unranked),
                    stats = StatsState.Unavailable,
                    player = PlayerState.Loaded(previewPlayer),
                ),
                onEvent = {},
            )
        }
    }
}

@Preview(name = "Details, ranked full combo, large font", fontScale = 2f)
@Composable
private fun ScoreDetailsLargeFontPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(
                    score = ScoreState.Loaded(PreviewScores.ranked),
                    stats = StatsState.Unavailable,
                    player = PlayerState.Loaded(previewPlayer),
                ),
                onEvent = {},
            )
        }
    }
}

@Preview(name = "Details, unranked, large font", fontScale = 2f)
@Composable
private fun ScoreDetailsUnrankedLargeFontPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(
                    score = ScoreState.Loaded(PreviewScores.unranked),
                    stats = StatsState.Unavailable,
                    player = PlayerState.Loaded(previewPlayer),
                ),
                onEvent = {},
            )
        }
    }
}

@Preview(name = "Details, error")
@Composable
private fun ScoreDetailsErrorPreview() {
    BlStatsTheme {
        Surface {
            ScoreDetailsScreen(
                state = ScoreDetailsUiState(score = ScoreState.Failed(DataError.Network)),
                onEvent = {},
            )
        }
    }
}

private val previewPlayer = Player(
    id = "76561190000000001",
    name = "Alice",
    avatarUrl = null,
    country = "UA",
    pp = 9120.5,
    rank = 8450,
    countryRank = 210,
)

private fun previewEntry(rank: Int, name: String, id: String, country: String) = LeaderboardEntry(
    scoreId = rank.toLong(),
    rank = rank,
    player = previewPlayer.copy(id = id, name = name, country = country),
    accuracy = 0.9871 - rank * 0.004,
    pp = 412.35 - rank * 20,
    fullCombo = rank != 3,
    missedNotes = rank,
    badCuts = 0,
    postedAt = Instant.parse("2026-11-01T12:00:00Z"),
)

@Preview(name = "Map leaderboard", heightDp = 700)
@Composable
private fun MapLeaderboardPreview() {
    val entries = listOf(
        previewEntry(1, "Bob", "2", "FR"),
        previewEntry(2, "Alice", previewPlayer.id, "UA"),
        previewEntry(3, "Carol", "3", "DE"),
    )
    BlStatsTheme {
        Surface {
            MapLeaderboardScreen(
                state = MapLeaderboardUiState(
                    header = LeaderboardHeader.Loaded(
                        MapLeaderboard(
                            id = PreviewScores.ranked.leaderboardId,
                            map = PreviewScores.ranked.map,
                            difficulty = PreviewScores.ranked.difficulty,
                            totalPlays = 1234,
                        ),
                    ),
                    myPlayerId = previewPlayer.id,
                    country = "UA",
                    yourPlace = PreviewScores.ranked,
                ),
                entries = flowOf(PagingData.from(entries)).collectAsLazyPagingItems(),
                onEvent = {},
            )
        }
    }
}
