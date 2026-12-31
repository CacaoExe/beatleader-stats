package io.github.nahaichukplaton.blstats.feature.maps.map

import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

class MapFormatTest {
    private fun difficulty(mode: String, difficulty: Difficulty) = BeatMapDifficulty(
        leaderboardId = "$mode-$difficulty",
        difficulty = MapDifficulty(difficulty, mode, stars = null, ranked = false),
        attempts = 0,
    )

    @Test
    fun `length is minutes and seconds`() {
        assertEquals("0:05", formatLength(5.seconds))
        assertEquals("2:03", formatLength(123.seconds))
        assertEquals("1:02:03", formatLength(3723.seconds))
    }

    @Test
    fun `upload date is in the given zone`() {
        val instant = Instant.parse("2025-11-10T23:30:00Z")
        assertEquals("Nov 10, 2025", formatUploadDate(instant, Locale.ENGLISH, ZoneOffset.UTC))
        assertEquals("Nov 11, 2025", formatUploadDate(instant, Locale.ENGLISH, ZoneId.of("Europe/Kyiv")))
    }

    @Test
    fun `standard goes from the hardest and other modes stand apart`() {
        val map = SampleData.beatMaps.first().copy(
            difficulties = listOf(
                difficulty("Standard", Difficulty.Normal),
                difficulty("Standard", Difficulty.ExpertPlus),
                difficulty("Lawless", Difficulty.Easy),
                difficulty("Lawless", Difficulty.Hard),
                difficulty("OneSaber", Difficulty.ExpertPlus),
            ),
        )

        assertEquals(
            listOf("Standard-ExpertPlus", "Standard-Normal"),
            map.standardDifficulties().map { it.leaderboardId },
        )
        assertEquals(
            listOf("Lawless-Hard", "Lawless-Easy", "OneSaber-ExpertPlus"),
            map.otherDifficulties().map { it.leaderboardId },
        )
    }
}
