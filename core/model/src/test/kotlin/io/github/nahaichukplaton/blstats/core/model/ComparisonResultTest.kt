package io.github.nahaichukplaton.blstats.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ComparisonResultTest {
    private val playerA = testPlayer("a")
    private val playerB = testPlayer("b")

    private fun comparison(hash: String, accA: Double?, accB: Double?): MapComparison {
        val scoreA = accA?.let { testScore(id = 1, playerId = "a", hash = hash, accuracy = it) }
        val scoreB = accB?.let { testScore(id = 2, playerId = "b", hash = hash, accuracy = it) }
        val any = checkNotNull(scoreA ?: scoreB)
        return MapComparison(map = any.map, difficulty = any.difficulty, scoreA = scoreA, scoreB = scoreB)
    }

    @Test
    fun `higher accuracy wins the map`() {
        assertEquals(ComparisonSide.A, comparison("h1", accA = 0.8886121, accB = 0.8466111).winner)
        assertEquals(ComparisonSide.B, comparison("h1", accA = 0.80, accB = 0.81).winner)
    }

    @Test
    fun `equal accuracy is a tie without a winner`() {
        assertNull(comparison("h1", accA = 0.9, accB = 0.9).winner)
    }

    @Test
    fun `map played by one player has no winner and is not common`() {
        val onlyA = comparison("h1", accA = 0.9, accB = null)

        assertNull(onlyA.winner)
        assertFalse(onlyA.isCommon)
    }

    @Test
    fun `accuracy difference is A minus B`() {
        assertEquals(0.05, checkNotNull(comparison("h1", accA = 0.90, accB = 0.85).accuracyDiff), 1e-9)
        assertNull(comparison("h1", accA = 0.90, accB = null).accuracyDiff)
    }

    @Test
    fun `result counts wins over common maps only`() {
        val result = ComparisonResult(
            playerA = playerA,
            playerB = playerB,
            maps = listOf(
                comparison("h1", accA = 0.90, accB = 0.85),
                comparison("h2", accA = 0.91, accB = 0.80),
                comparison("h3", accA = 0.70, accB = 0.75),
                comparison("h4", accA = 0.88, accB = 0.88),
                comparison("h5", accA = 0.95, accB = null),
                comparison("h6", accA = null, accB = 0.95),
            ),
        )

        assertEquals(4, result.commonMaps.size)
        assertEquals(2, result.winsA)
        assertEquals(1, result.winsB)
        assertEquals(1, result.ties)
    }

    @Test
    fun `empty comparison has zero wins`() {
        val result = ComparisonResult(playerA, playerB, maps = emptyList())

        assertEquals(0, result.winsA)
        assertEquals(0, result.winsB)
        assertEquals(0, result.ties)
    }
}
