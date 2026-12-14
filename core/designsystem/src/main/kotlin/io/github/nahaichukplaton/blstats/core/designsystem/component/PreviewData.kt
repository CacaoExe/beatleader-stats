package io.github.nahaichukplaton.blstats.core.designsystem.component

import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** Данные для @Preview компонентов этого модуля. */
internal object PreviewData {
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

    val rankedFullCombo = Score(
        id = 1L,
        playerId = "76561198000000000",
        leaderboardId = "1a0b691",
        map = map,
        difficulty = MapDifficulty(difficulty = Difficulty.ExpertPlus, mode = "Standard", stars = 9.87, ranked = true),
        accuracy = 0.9642,
        pp = 412.35,
        rank = 12,
        modifiers = emptyList(),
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

    val rankedWithMisses = rankedFullCombo.copy(
        id = 2L,
        difficulty = MapDifficulty(difficulty = Difficulty.Expert, mode = "Standard", stars = 7.4, ranked = true),
        accuracy = 0.9105,
        pp = 268.9,
        modifiers = listOf("FS", "PM"),
        missedNotes = 2,
        badCuts = 1,
        fullCombo = false,
    )

    val unrankedLongTitle = rankedFullCombo.copy(
        id = 3L,
        map = map.copy(
            name = "A Very Long Song Title That Does Not Fit Into One Line Of The Card",
            author = "Some Artist With A Long Name",
            mapper = "MapperWithLongName",
        ),
        difficulty = MapDifficulty(difficulty = Difficulty.Hard, mode = "Standard", stars = null, ranked = false),
        accuracy = 0.8731,
        pp = 0.0,
        missedNotes = 1,
        badCuts = 0,
        fullCombo = false,
    )
}
