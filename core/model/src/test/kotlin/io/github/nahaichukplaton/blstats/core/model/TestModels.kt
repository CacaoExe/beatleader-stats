package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant
import kotlin.time.Duration.Companion.seconds

internal fun testPlayer(id: String) = Player(
    id = id,
    name = "Player $id",
    avatarUrl = null,
    country = "UA",
    pp = 8000.0,
    rank = 9000,
    countryRank = 100,
)

internal fun testScore(id: Long, playerId: String, hash: String, accuracy: Double) = Score(
    id = id,
    playerId = playerId,
    leaderboardId = "lb-$hash",
    map = MapInfo(
        hash = hash,
        name = "Song $hash",
        subName = "",
        author = "Author",
        mapper = "Mapper",
        coverUrl = null,
        bpm = 180.0,
        duration = 200.seconds,
    ),
    difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 9.5, ranked = true),
    accuracy = accuracy,
    pp = 300.0,
    rank = 1000,
    modifiers = emptyList(),
    missedNotes = 0,
    badCuts = 0,
    fullCombo = true,
    maxCombo = 1000,
    baseScore = 1_000_000,
    modifiedScore = 1_000_000,
    bombCuts = 0,
    wallsHit = 0,
    pauses = 0,
    postedAt = Instant.ofEpochSecond(1_792_607_977),
    hasReplay = true,
)
