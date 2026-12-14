package io.github.nahaichukplaton.blstats.feature.scores.format

import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/** Точный вид даты зависит от версии CLDR, поэтому проверяются только её части. */
class ScoreDateTest {
    private val instant = Instant.parse("2026-11-01T12:05:00Z")
    private val ru = Locale.forLanguageTag("ru-RU")

    @Test
    fun `date contains year and local time`() {
        val text = formatScoreDate(instant, ru, ZoneOffset.UTC)

        assertTrue("2026" in text, text)
        assertTrue("12:05" in text, text)
    }

    @Test
    fun `time is shown in the given zone`() {
        val text = formatScoreDate(instant, ru, ZoneId.of("Europe/Kyiv"))

        assertTrue("14:05" in text, text)
    }

    @Test
    fun `date across midnight moves to the next day in the given zone`() {
        val lateEvening = Instant.parse("2026-11-01T23:30:00Z")

        val text = formatScoreDate(lateEvening, ru, ZoneId.of("Europe/Kyiv"))

        assertTrue(text.startsWith("2 "), text)
    }

    @Test
    fun `month name follows the locale`() {
        assertNotEquals(
            formatScoreDate(instant, ru, ZoneOffset.UTC),
            formatScoreDate(instant, Locale.ENGLISH, ZoneOffset.UTC),
        )
    }
}
