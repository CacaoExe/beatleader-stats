package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class MapStatRowsTest {
    private val base = SampleData.scores[1].copy(
        accuracy = 0.9,
        pp = 300.0,
        rank = 100,
        modifiedScore = 700_000,
        maxCombo = 600,
        missedNotes = 2,
        badCuts = 1,
        bombCuts = 1,
        wallsHit = 1,
        pauses = 1,
        fullCombo = false,
        modifiers = emptyList(),
    )

    @Test
    fun `higher is better for accuracy, pp, score and combo`() {
        val better = base.copy(accuracy = 0.95, pp = 400.0, modifiedScore = 800_000, maxCombo = 700)

        listOf(MapStatRow.Accuracy, MapStatRow.Pp, MapStatRow.Score, MapStatRow.MaxCombo).forEach { row ->
            assertEquals(ComparisonSide.A, row.betterSide(better, base), row.name)
            assertEquals(ComparisonSide.B, row.betterSide(base, better), row.name)
        }
    }

    @Test
    fun `lower is better for rank, misses, bad cuts, bombs, walls and pauses`() {
        val better = base.copy(rank = 5, missedNotes = 0, badCuts = 0, bombCuts = 0, wallsHit = 0, pauses = 0)

        listOf(
            MapStatRow.Rank,
            MapStatRow.MissedNotes,
            MapStatRow.BadCuts,
            MapStatRow.BombsHit,
            MapStatRow.WallsHit,
            MapStatRow.Pauses,
        ).forEach { row ->
            assertEquals(ComparisonSide.A, row.betterSide(better, base), row.name)
            assertEquals(ComparisonSide.B, row.betterSide(base, better), row.name)
        }
    }

    @Test
    fun `an unknown rank loses to a known one`() {
        val unknown = base.copy(rank = 0)

        assertEquals(ComparisonSide.A, MapStatRow.Rank.betterSide(base, unknown))
        assertEquals(ComparisonSide.B, MapStatRow.Rank.betterSide(unknown, base))
        assertNull(MapStatRow.Rank.betterSide(unknown, unknown))
    }

    @Test
    fun `full combo beats no full combo`() {
        val fc = base.copy(fullCombo = true)

        assertEquals(ComparisonSide.A, MapStatRow.FullCombo.betterSide(fc, base))
        assertEquals(ComparisonSide.B, MapStatRow.FullCombo.betterSide(base, fc))
        assertNull(MapStatRow.FullCombo.betterSide(fc, fc))
        assertNull(MapStatRow.FullCombo.betterSide(base, base))
    }

    @Test
    fun `equal values highlight nobody`() {
        MapStatRow.entries.forEach { assertNull(it.betterSide(base, base.copy(id = 99)), it.name) }
    }

    @Test
    fun `modifiers and date are never highlighted`() {
        val other = base.copy(modifiers = listOf("PM"), postedAt = Instant.parse("2030-01-01T00:00:00Z"))

        assertNull(MapStatRow.Modifiers.betterSide(other, base))
        assertNull(MapStatRow.Date.betterSide(other, base))
    }

    @Test
    fun `nobody is highlighted when a side did not play`() {
        MapStatRow.entries.forEach {
            assertNull(it.betterSide(base, null), it.name)
            assertNull(it.betterSide(null, base), it.name)
            assertNull(it.betterSide(null, null), it.name)
        }
    }

    @Test
    fun `pp of an unranked score is not compared`() {
        assertNull(MapStatRow.Pp.betterSide(base.copy(pp = 0.0), base))
        assertNull(MapStatRow.Pp.betterSide(base, base.copy(pp = 0.0)))
    }

    @Test
    fun `pp row is hidden when neither side has pp`() {
        val rows = visibleStatRows(base.copy(pp = 0.0), base.copy(pp = 0.0))

        assertFalse(MapStatRow.Pp in rows)
        assertEquals(MapStatRow.entries - MapStatRow.Pp, rows)
    }

    @Test
    fun `pp row stays when one side has pp`() {
        assertTrue(MapStatRow.Pp in visibleStatRows(base, base.copy(pp = 0.0)))
        assertTrue(MapStatRow.Pp in visibleStatRows(base.copy(pp = 0.0), base))
        assertTrue(MapStatRow.Pp in visibleStatRows(base, null))
    }

    @Test
    fun `pp row is hidden when the only played side has no pp`() {
        assertFalse(MapStatRow.Pp in visibleStatRows(null, base.copy(pp = 0.0)))
    }

    @Test
    fun `rows come in the order of the design`() {
        assertEquals(
            listOf(
                MapStatRow.Accuracy,
                MapStatRow.Pp,
                MapStatRow.Rank,
                MapStatRow.Score,
                MapStatRow.MaxCombo,
                MapStatRow.MissedNotes,
                MapStatRow.BadCuts,
                MapStatRow.BombsHit,
                MapStatRow.WallsHit,
                MapStatRow.Pauses,
                MapStatRow.FullCombo,
                MapStatRow.Modifiers,
                MapStatRow.Date,
            ),
            MapStatRow.entries,
        )
    }

    @Test
    fun `date is written in the locale of the app without the time`() {
        val moment = Instant.parse("2026-11-28T23:30:00Z")

        assertEquals("Nov 28, 2026", formatStatDate(moment, Locale.US, ZoneOffset.UTC))
        assertEquals("Nov 29, 2026", formatStatDate(moment, Locale.US, ZoneOffset.ofHours(2)))
        assertTrue(formatStatDate(moment, Locale.forLanguageTag("ru"), ZoneOffset.UTC).startsWith("28"))
    }
}
