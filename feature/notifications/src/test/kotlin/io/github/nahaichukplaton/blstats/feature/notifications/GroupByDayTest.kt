package io.github.nahaichukplaton.blstats.feature.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class GroupByDayTest {
    @Test
    fun `records are grouped by local day, newest first`() {
        val records = listOf(
            record(3, Instant.parse("2026-12-10T22:30:00Z")),
            record(2, Instant.parse("2026-12-10T08:00:00Z")),
            record(1, Instant.parse("2026-12-08T23:59:00Z")),
        )

        val groups = groupByDay(records, previousSeenAt = null, zone = ZoneOffset.UTC)

        assertEquals(listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 8)), groups.map { it.date })
        assertEquals(listOf(listOf(3L, 2L), listOf(1L)), groups.map { day -> day.rows.map { it.record.id } })
    }

    @Test
    fun `the day depends on the time zone`() {
        val records = listOf(record(1, Instant.parse("2026-12-10T22:30:00Z")))

        val groups = groupByDay(records, previousSeenAt = null, zone = ZoneId.of("Asia/Tokyo"))

        assertEquals(LocalDate.of(2026, 12, 11), groups.single().date)
    }

    @Test
    fun `only records found after the previous visit are new`() {
        val seen = Instant.parse("2026-12-10T10:00:00Z")
        val records = listOf(
            record(3, Instant.parse("2026-12-10T10:00:01Z")),
            record(2, seen),
            record(1, Instant.parse("2026-12-10T09:00:00Z")),
        )

        val rows = groupByDay(records, seen, ZoneOffset.UTC).single().rows

        assertEquals(listOf(true, false, false), rows.map { it.isNew })
    }
}
