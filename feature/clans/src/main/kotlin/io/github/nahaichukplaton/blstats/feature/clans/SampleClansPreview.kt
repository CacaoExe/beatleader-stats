package io.github.nahaichukplaton.blstats.feature.clans

import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** Данные для `@Preview` экранов клана. */
internal object SampleClansPreview {
    val summary = ClanSummary(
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

    val details = ClanDetails(summary = summary, description = "We play fast maps and have fun. https://discord.gg/abc")

    val history = (0L..20L).map { day ->
        ClanHistoryPoint(
            timestamp = Instant.ofEpochSecond(1_796_000_000 + day * 86_400),
            pp = 120_000.0 + day * 150,
            capturedMapsCount = 300 + day.toInt(),
            rankedPoolPercentCaptured = 0.12,
        )
    }

    val ranking = listOf(
        ClanSummary(2, "CATT", "Cats", "#47ffaf", null, 1, 483219.66, 209, 0.9312, 1207, 0.3, 9800.0),
        ClanSummary(3, "NFL", "No Fail League", "#ff4757", null, 2, 201500.5, 87, 0.9401, 640, 0.16, 4210.0),
        summary,
    )

    val members = listOf(
        Player("1", "Alice", null, "UA", 12345.6, 12, 1, listOf(Clan(1, "UKR", "#ffdd00"))),
        Player("2", "Bob", null, "FR", 9876.5, 140, 9, listOf(Clan(1, "UKR", "#ffdd00"))),
    )

    val maps = listOf(
        ClanMap(
            leaderboardId = "b72491",
            map = MapInfo("h1", "Falling Stars", "", "Demo Artist", "Demo Mapper", null, 0.0, 214.seconds),
            difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
            rank = 1,
            pp = ClanMapPp.Total(4321.5),
            averageAccuracy = 0.9321,
        ),
    )
}
