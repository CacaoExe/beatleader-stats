package io.github.nahaichukplaton.blstats.feature.scores.details

import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class DetailsCardPartsTest {
    private val hand = HandStats(
        averageCut = 105.9,
        misses = 0,
        badCuts = 0,
        bombCuts = 0,
        timing = 0.03,
        preswing = 1.2,
        postswing = 1.2,
    )

    private val stats = ScoreStats(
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

    @Test
    fun `shows both parts when stats are complete`() {
        assertEquals(DetailsCardParts(fcAccuracy = true, hands = true), detailsCardParts(stats))
    }

    @Test
    fun `omits fc accuracy when it is zero`() {
        assertEquals(DetailsCardParts(fcAccuracy = false, hands = true), detailsCardParts(stats.copy(fcAccuracy = 0.0)))
    }

    @Test
    fun `omits fc accuracy when it is not a number`() {
        assertEquals(
            DetailsCardParts(fcAccuracy = false, hands = true),
            detailsCardParts(stats.copy(fcAccuracy = Double.NaN)),
        )
    }

    @Test
    fun `omits hands when both averages are zero`() {
        val noHands = stats.copy(left = hand.copy(averageCut = 0.0), right = hand.copy(averageCut = 0.0))
        assertEquals(DetailsCardParts(fcAccuracy = true, hands = false), detailsCardParts(noHands))
    }

    @Test
    fun `has no card when there is nothing to show`() {
        val empty = stats.copy(
            fcAccuracy = 0.0,
            left = hand.copy(averageCut = 0.0),
            right = hand.copy(averageCut = 0.0),
        )
        assertEquals(DetailsCardParts(fcAccuracy = false, hands = false), detailsCardParts(empty))
        assertEquals(false, detailsCardParts(empty).isNotEmpty)
    }
}
