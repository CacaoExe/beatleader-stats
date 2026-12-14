package io.github.nahaichukplaton.blstats.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ScoreTest {
    @Test
    fun `mistakes add misses, bad cuts, bombs and walls`() {
        val score = testScore(id = 1, playerId = "p", hash = "h", accuracy = 0.9)
            .copy(missedNotes = 1, badCuts = 2, bombCuts = 3, wallsHit = 4)

        assertEquals(10, score.mistakes)
    }
}
