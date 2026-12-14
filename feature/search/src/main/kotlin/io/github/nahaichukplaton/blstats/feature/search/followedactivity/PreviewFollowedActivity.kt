package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** Данные для @Preview экрана активности подписок. */
internal object PreviewFollowedActivity {
    private val friend = FollowedPlayer(
        id = "76561190000000004",
        name = "MutualFriend",
        avatarUrl = null,
        mutual = true,
    )

    private val map = MapInfo(
        hash = "ABCDEF",
        name = "Preview Song",
        subName = "",
        author = "Some Artist",
        mapper = "Mapper",
        coverUrl = null,
        bpm = 160.0,
        duration = 180.seconds,
    )

    private val score = Score(
        id = 1,
        playerId = friend.id,
        leaderboardId = "1",
        map = map,
        difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 9.4, ranked = true),
        accuracy = 0.9312,
        pp = 301.7,
        rank = 12,
        modifiers = emptyList(),
        missedNotes = 2,
        badCuts = 0,
        fullCombo = false,
        maxCombo = 400,
        baseScore = 1_000_000,
        modifiedScore = 1_000_000,
        bombCuts = 0,
        wallsHit = 0,
        pauses = 0,
        postedAt = Instant.parse("2026-12-01T12:00:00Z"),
        hasReplay = true,
    )

    val feed = listOf(
        FollowedScore(score, friend),
        FollowedScore(score.copy(id = 2, accuracy = 0.9655, pp = 0.0, fullCombo = true, missedNotes = 0), friend),
    )
}
