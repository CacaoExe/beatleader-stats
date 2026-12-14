package io.github.nahaichukplaton.blstats.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class LeaderboardKeyTest {
    private val hash = "4E113BAF37B911240D313DA330830FB873D3AB78"

    @Test
    fun `hash is stored in lower case`() {
        assertEquals(hash.lowercase(), LeaderboardKey(hash, Difficulty.ExpertPlus, "Standard").hash)
    }

    @Test
    fun `keys with different hash case are equal`() {
        val upper = LeaderboardKey(hash, Difficulty.ExpertPlus, "Standard")
        val lower = LeaderboardKey(hash.lowercase(), Difficulty.ExpertPlus, "Standard")

        assertEquals(upper, lower)
        assertEquals(upper.hashCode(), lower.hashCode())
        assertEquals(1, setOf(upper, lower).size)
    }

    @Test
    fun `difficulty and mode distinguish keys`() {
        val key = LeaderboardKey(hash, Difficulty.ExpertPlus, "Standard")

        assertNotEquals(key, LeaderboardKey(hash, Difficulty.Expert, "Standard"))
        assertNotEquals(key, LeaderboardKey(hash, Difficulty.ExpertPlus, "OneSaber"))
    }

    @Test
    fun `score exposes the key of its leaderboard`() {
        val score = testScore(id = 1, playerId = "a", hash = hash, accuracy = 0.9)

        assertEquals(LeaderboardKey(hash, Difficulty.ExpertPlus, "Standard"), score.key)
    }
}
