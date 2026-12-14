package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

@Suppress("MagicNumber")
private object PreviewComparison {
    private fun player(id: String, name: String, pp: Double, rank: Int, accuracy: Double) = Player(
        id = id,
        name = name,
        avatarUrl = null,
        country = "UA",
        pp = pp,
        rank = rank,
        countryRank = rank / 40,
        stats = PlayerStats(
            accPp = pp * 0.6,
            passPp = pp * 0.3,
            techPp = pp * 0.1,
            lastWeekPp = pp,
            lastWeekRank = rank,
            lastWeekCountryRank = rank / 40,
            averageRankedAccuracy = accuracy,
            topPp = pp / 25,
            totalPlayCount = 200,
            rankedPlayCount = 150,
        ),
    )

    val alice = player(id = "76561190000000001", name = "Alice", pp = 9120.5, rank = 8450, accuracy = 0.8912)
    val bob = player(id = "76561190000000002", name = "Bob The Second", pp = 8600.0, rank = 9880, accuracy = 0.8655)

    private fun score(id: Long, player: Player, mapIndex: Int, accuracy: Double): Score = Score(
        id = id,
        playerId = player.id,
        leaderboardId = "lb$mapIndex",
        map = MapInfo(
            hash = mapIndex.toString().repeat(40),
            name = listOf("Falling Stars", "Moonlight Run With A Rather Long Title", "Quiet Garden")[mapIndex],
            subName = "",
            author = "Artist",
            mapper = "Mapper",
            coverUrl = null,
            bpm = 175.0,
            duration = 200.seconds,
        ),
        difficulty = MapDifficulty(difficulty = Difficulty.ExpertPlus, mode = "Standard", stars = 9.5, ranked = true),
        accuracy = accuracy,
        pp = accuracy * 400,
        rank = 100,
        modifiers = emptyList(),
        missedNotes = 2,
        badCuts = 0,
        fullCombo = false,
        maxCombo = 500,
        baseScore = 1_000_000,
        modifiedScore = 1_000_000,
        bombCuts = 0,
        wallsHit = 0,
        pauses = 0,
        postedAt = Instant.parse("2026-11-01T12:00:00Z"),
        hasReplay = true,
    )

    private fun row(scoreA: Score?, scoreB: Score?): MapComparison {
        val any = checkNotNull(scoreA ?: scoreB)
        return MapComparison(any.map, any.difficulty, scoreA, scoreB)
    }

    val result = ComparisonResult(
        playerA = alice,
        playerB = bob,
        maps = listOf(
            row(
                score(1, alice, mapIndex = 0, accuracy = 0.9312).copy(fullCombo = true, missedNotes = 0),
                score(2, bob, mapIndex = 0, accuracy = 0.9105),
            ),
            row(score(3, alice, mapIndex = 1, accuracy = 0.9655), score(4, bob, mapIndex = 1, accuracy = 0.9701)),
            row(score(5, alice, mapIndex = 2, accuracy = 0.8797), null),
        ),
    )

    val slotA = SlotState.Selected(alice.id, alice)
    val slotB = SlotState.Selected(bob.id, bob)
}

@Composable
private fun CompareScreenPreview(state: CompareUiState) {
    BlStatsTheme {
        Surface {
            CompareScreen(state = state, onEvent = {})
        }
    }
}

@Preview(name = "Loaded")
@Composable
private fun CompareLoadedPreview() {
    CompareScreenPreview(
        CompareUiState(
            playerA = PreviewComparison.slotA,
            playerB = PreviewComparison.slotB,
            comparison = ComparisonState.Loaded(PreviewComparison.result),
            onlyCommon = false,
        ),
    )
}

@Preview(name = "No search match")
@Composable
private fun CompareNoMatchPreview() {
    CompareScreenPreview(
        CompareUiState(
            playerA = PreviewComparison.slotA,
            playerB = PreviewComparison.slotB,
            comparison = ComparisonState.Loaded(PreviewComparison.result),
            onlyCommon = false,
            query = "zzz",
        ),
    )
}

@Preview(name = "Pinned")
@Composable
private fun ComparePinnedPreview() {
    CompareScreenPreview(
        CompareUiState(
            playerA = PreviewComparison.slotA,
            playerB = PreviewComparison.slotB,
            comparison = ComparisonState.Loaded(PreviewComparison.result),
            onlyCommon = false,
            pin = PinState.Pinned,
        ),
    )
}

@Preview(name = "Nothing picked")
@Composable
private fun CompareIdlePreview() {
    CompareScreenPreview(CompareUiState())
}

@Preview(name = "Loading")
@Composable
private fun CompareLoadingPreview() {
    CompareScreenPreview(
        CompareUiState(
            playerA = PreviewComparison.slotA,
            playerB = SlotState.Selected(PreviewComparison.bob.id, player = null),
            comparison = ComparisonState.Loading,
        ),
    )
}

@Preview(name = "Error")
@Composable
private fun CompareErrorPreview() {
    CompareScreenPreview(
        CompareUiState(
            playerA = PreviewComparison.slotA,
            playerB = PreviewComparison.slotB,
            comparison = ComparisonState.Failed(DataError.RateLimited()),
        ),
    )
}

@Preview(name = "Map rows: winner, tie, one player, pp on one side, unranked", widthDp = 360)
@Composable
private fun MapRowsPreview() {
    val maps = PreviewComparison.result.maps
    val equal = maps[0].let { it.copy(scoreB = it.scoreA?.copy(id = 9)) }
    val onlyB = maps[1].copy(scoreA = null)
    val oneSidePp = maps[1].let { it.copy(scoreB = it.scoreB?.copy(pp = 0.0)) }
    val unranked = oneSidePp.copy(
        difficulty = oneSidePp.difficulty.copy(stars = null, ranked = false),
        scoreA = oneSidePp.scoreA?.copy(pp = 0.0),
    )
    BlStatsTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (maps + equal + onlyB + oneSidePp + unranked).forEach { row ->
                    MapRow(
                        map = row,
                        nameA = "Alice",
                        nameB = "Bob",
                        highlightOptions = emptyList(),
                        onCompareStats = {},
                        onOpenHighlight = {},
                    )
                }
            }
        }
    }
}
