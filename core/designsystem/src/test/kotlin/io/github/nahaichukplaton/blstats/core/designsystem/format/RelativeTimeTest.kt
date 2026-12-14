package io.github.nahaichukplaton.blstats.core.designsystem.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class RelativeTimeTest {
    private val now = Instant.parse("2026-12-04T12:00:00Z")

    private fun age(ago: Duration) = relativeAge(now.minus(ago), now)

    @Test
    fun `under a minute is just now`() {
        assertEquals(RelativeAge.JustNow, age(Duration.ofSeconds(59)))
    }

    @Test
    fun `a moment in the future counts as just now`() {
        assertEquals(RelativeAge.JustNow, relativeAge(now.plusSeconds(30), now))
    }

    @Test
    fun `minutes hours and days use the largest whole unit`() {
        assertEquals(RelativeAge.Minutes(1), age(Duration.ofSeconds(60)))
        assertEquals(RelativeAge.Minutes(59), age(Duration.ofMinutes(59).plusSeconds(59)))
        assertEquals(RelativeAge.Hours(1), age(Duration.ofMinutes(60)))
        assertEquals(RelativeAge.Hours(3), age(Duration.ofHours(3).plusMinutes(40)))
        assertEquals(RelativeAge.Days(1), age(Duration.ofHours(24)))
        assertEquals(RelativeAge.Days(6), age(Duration.ofDays(6).plusHours(23)))
    }

    @Test
    fun `a week or more is shown as a date`() {
        assertEquals(RelativeAge.Older, age(Duration.ofDays(7)))
    }

    @Test
    fun `the date has the year and follows the locale`() {
        val then = Instant.parse("2026-11-01T12:05:00Z")

        val ru = formatShortDate(then, Locale.forLanguageTag("ru-RU"), ZoneOffset.UTC)
        val en = formatShortDate(then, Locale.ENGLISH, ZoneOffset.UTC)

        assertTrue("2026" in ru && "2026" in en)
        assertTrue(ru != en)
    }
}
