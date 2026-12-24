package io.github.nahaichukplaton.blstats.feature.clans

import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import java.time.Instant

/** Кланы для тестов экранов и ViewModel. */
object SampleClans {
    val ukr = ClanSummary(
        id = 1,
        tag = "UKR",
        name = "Ukrainian Saber Community",
        color = "#ffdd00",
        iconUrl = null,
        rank = 3,
        pp = 123456.78,
        playersCount = 142,
        averageAccuracy = 0.9512,
        capturedMapsCount = 321,
        rankedPoolPercentCaptured = 0.1234,
        averageRank = 1234.5,
    )

    val catt = ukr.copy(
        id = 2,
        tag = "CATT",
        name = "Cats",
        color = "#47ffaf",
        rank = 4,
        pp = 99000.0,
        playersCount = 12,
    )

    val summaries = listOf(ukr, catt)

    val ukrDetails = ClanDetails(summary = ukr, description = "<p>We play <b>fast</b> maps &amp; have fun</p>")

    val members = listOf(SampleData.alice, SampleData.bob)

    /** Точки истории от старых к новым, по одной в сутки. */
    val history = listOf(319, 320, 321).mapIndexed { day, captured ->
        ClanHistoryPoint(
            timestamp = Instant.ofEpochSecond(1_797_811_385L + day * 86_400L),
            pp = 120_000.0 + day * 1_500.0,
            capturedMapsCount = captured,
            rankedPoolPercentCaptured = 0.12,
        )
    }

    /** Захваченная карта и карта, где клан второй. */
    val maps = listOf(
        ClanMap(
            leaderboardId = "b72491",
            map = SampleData.maps[0],
            difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
            rank = 1,
            pp = ClanMapPp.Total(4321.5),
            averageAccuracy = 0.9321,
        ),
        ClanMap(
            leaderboardId = "c11111",
            map = SampleData.maps[1],
            difficulty = MapDifficulty(Difficulty.Expert, mode = "Standard", stars = 8.1, ranked = true),
            rank = 2,
            pp = ClanMapPp.Total(1200.0),
            averageAccuracy = 0.9,
        ),
    )
}
