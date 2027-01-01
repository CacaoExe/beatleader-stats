package io.github.nahaichukplaton.blstats.feature.maps.events

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class EventDateTest {
    private val now = Instant.parse("2026-12-10T12:00:00Z")

    private fun format(date: String, zone: ZoneId = ZoneOffset.UTC) =
        formatEventDate(Instant.parse(date), now, Locale.US, zone)

    @Test
    fun `year is written only when it is another one`() {
        assertEquals("Nov 7", format("2026-11-07T10:00:00Z"))
        assertEquals("Nov 7, 2025", format("2025-11-07T10:00:00Z"))
        assertEquals("Jan 5, 2027", format("2027-01-05T10:00:00Z"))
    }

    @Test
    fun `day and year are those of the time zone`() {
        assertEquals("Dec 31", format("2027-01-01T03:00:00Z", ZoneId.of("America/New_York")))
        assertEquals("Jan 1, 2027", format("2026-12-31T20:00:00Z", ZoneId.of("Asia/Tokyo")))
    }

    @Test
    fun `event ends at its exact time`() {
        assertFalse(hasEnded(now.plusSeconds(1), now))
        assertTrue(hasEnded(now, now))
        assertTrue(hasEnded(now.minusSeconds(1), now))
    }
}
