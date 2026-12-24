package io.github.nahaichukplaton.blstats.core.model

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class ClanMapTest {
    private fun clanMap(rank: Int) = ClanMap(
        leaderboardId = "b72491",
        map = MapInfo("h1", "Song", "", "Author", "Mapper", null, 0.0, 0.seconds),
        difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
        rank = rank,
        pp = ClanMapPp.Total(4321.5),
        averageAccuracy = 0.93,
    )

    @Test
    fun `only the first place means the map is captured`() {
        assertTrue(clanMap(rank = 1).isCaptured)
        assertFalse(clanMap(rank = 2).isCaptured)
        assertFalse(clanMap(rank = 0).isCaptured)
    }
}
