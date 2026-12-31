package io.github.nahaichukplaton.blstats.feature.maps.events

import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import java.time.Instant

/** События для превью: одно идёт, другое закончилось в прошлом году. */
@Suppress("MagicNumber") // Выдуманные значения для превью.
internal object PreviewEvents {
    val now: Instant = Instant.parse("2026-12-10T12:00:00Z")

    val events = listOf(
        event(2, "Winter Cup", now.plusSeconds(864_000), playerCount = 245),
        event(1, "Summer Contest", now.minusSeconds(31_536_000), playerCount = 1),
    )

    val participants = (1..4).map { place ->
        EventParticipant(
            id = "$place",
            name = "Demo Player $place",
            avatarUrl = null,
            country = "FI",
            score = 900.0 - place * 12.5,
            rank = place,
            countryRank = place,
        )
    }

    private fun event(id: Int, name: String, endsAt: Instant, playerCount: Int) = BeatLeaderEvent(
        id = id,
        name = name,
        description = "Play the demo maps and get to the top of the event.",
        imageUrl = null,
        endsAt = endsAt,
        playlistId = id,
        scoreUnit = EventScoreUnit.Pp,
        playerCount = playerCount,
        leader = null,
    )
}
