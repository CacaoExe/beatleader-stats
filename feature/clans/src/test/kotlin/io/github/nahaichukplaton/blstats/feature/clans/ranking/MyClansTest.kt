package io.github.nahaichukplaton.blstats.feature.clans.ranking

import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MyClansTest {
    private val small = clan("SMALL", captured = 1, pp = 10.0, accuracy = 0.97, players = 5, averageRank = 900.0)
    private val large = clan("LARGE", captured = 50, pp = 900.0, accuracy = 0.91, players = 90, averageRank = 7_000.0)
    private val middle = clan("MIDDLE", captured = 7, pp = 300.0, accuracy = 0.94, players = 40, averageRank = 30.5)

    @Suppress("LongParameterList") // По одному значению на каждую сортировку.
    private fun clan(tag: String, captured: Int, pp: Double, accuracy: Double, players: Int, averageRank: Double) =
        SampleClans.ukr.copy(
            tag = tag,
            capturedMapsCount = captured,
            pp = pp,
            averageAccuracy = accuracy,
            playersCount = players,
            averageRank = averageRank,
        )

    private fun List<ClanSummary>.tags(sort: ClanSort) = sortedLikeRanking(sort).map { it.tag }

    @Test
    fun `best clans go first in every sort`() {
        val clans = listOf(small, large, middle)

        assertEquals(listOf("LARGE", "MIDDLE", "SMALL"), clans.tags(ClanSort.Captured))
        assertEquals(listOf("LARGE", "MIDDLE", "SMALL"), clans.tags(ClanSort.Pp))
        assertEquals(listOf("SMALL", "MIDDLE", "LARGE"), clans.tags(ClanSort.Accuracy))
        assertEquals(listOf("LARGE", "MIDDLE", "SMALL"), clans.tags(ClanSort.Players))
        assertEquals(listOf("MIDDLE", "SMALL", "LARGE"), clans.tags(ClanSort.AverageRank))
    }

    @Test
    fun `clan without a value goes last`() {
        val clans = listOf(small.copy(tag = "NONE", averageAccuracy = 0.0, averageRank = 0.0), small, large)

        assertEquals(listOf("SMALL", "LARGE", "NONE"), clans.tags(ClanSort.Accuracy))
        assertEquals(listOf("SMALL", "LARGE", "NONE"), clans.tags(ClanSort.AverageRank))
    }

    @Test
    fun `equal clans keep the order of the profile`() {
        val clans = listOf("B", "A", "C").map { small.copy(tag = it) }

        ClanSort.entries.forEach { sort -> assertEquals(listOf("B", "A", "C"), clans.tags(sort), "$sort") }
    }

    @Test
    fun `official places never go backwards when the captured maps are equal`() {
        val clans = listOf(1_235, 900, 2_001).map { small.copy(tag = "#$it", rank = it, capturedMapsCount = 0) }

        assertEquals(listOf("#900", "#1235", "#2001"), clans.tags(ClanSort.Captured))
        // Место по захватам в другой сортировке ни при чём.
        assertEquals(listOf("#1235", "#900", "#2001"), clans.tags(ClanSort.Pp))
    }
}
