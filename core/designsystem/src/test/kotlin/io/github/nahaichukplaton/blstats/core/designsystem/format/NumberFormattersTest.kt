package io.github.nahaichukplaton.blstats.core.designsystem.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue

class NumberFormattersTest {
    private val en = Locale.ENGLISH
    private val ru = Locale.forLanguageTag("ru-RU")

    /** Разные версии CLDR ставят разные неразрывные пробелы; для сравнения приводим их к обычному. */
    private fun String.normalizeSpaces(): String = replace(' ', ' ').replace(' ', ' ')

    @Test
    fun `accuracy fraction is shown as percent with two decimals`() {
        assertEquals("96.42%", formatAccuracy(0.9642, en))
        assertEquals("96,42 %", formatAccuracy(0.9642, ru).normalizeSpaces())
    }

    @Test
    fun `accuracy keeps trailing zeros at the bounds`() {
        assertEquals("0.00%", formatAccuracy(0.0, en))
        assertEquals("100.00%", formatAccuracy(1.0, en))
        assertEquals("90.50%", formatAccuracy(0.905, en))
    }

    @Test
    fun `decimal uses locale separators and two decimals by default`() {
        assertEquals("412.35", formatDecimal(412.35, en))
        assertEquals("412,35", formatDecimal(412.35, ru))
        assertEquals("0.00", formatDecimal(0.0, en))
        assertEquals("12,345.60", formatDecimal(12_345.6, en))
    }

    @Test
    fun `decimal respects requested fraction digits`() {
        assertEquals("7.5", formatDecimal(7.46, en, fractionDigits = 1))
        assertEquals("7", formatDecimal(7.46, en, fractionDigits = 0))
    }

    @Test
    fun `count groups thousands by locale`() {
        assertEquals("1,234", formatCount(1234, en))
        assertEquals("1 234", formatCount(1234, ru).normalizeSpaces())
        assertEquals("1,234,567", formatCount(1_234_567, en))
        assertEquals("7", formatCount(7, en))
        assertEquals("0", formatCount(0, en))
    }

    @Test
    fun `repeated calls with alternating locales and digits do not mix formats`() {
        repeat(3) {
            assertEquals("1,234.5", formatDecimal(1234.5, en, fractionDigits = 1))
            assertEquals("1,234.50", formatDecimal(1234.5, en, fractionDigits = 2))
            assertEquals("1,234.5", formatDecimal(1234.5, en, fractionDigits = 1))
            assertEquals("1234,50", formatDecimal(1234.5, ru).normalizeSpaces().replace(" ", ""))
            assertEquals("96.42%", formatAccuracy(0.9642, en))
            assertEquals("1,234", formatCount(1234, en))
            assertEquals("1 234", formatCount(1234, ru).normalizeSpaces())
        }
    }

    @Test
    fun `formatting from several threads gives the same result`() {
        val results = ConcurrentLinkedQueue<String>()
        val errors = ConcurrentLinkedQueue<Throwable>()
        val threads = List(ThreadCount) {
            Thread {
                try {
                    repeat(Repeats) { results += formatDecimal(1234.5, en) + formatCount(1234, ru).normalizeSpaces() }
                } catch (e: Throwable) {
                    errors += e
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        assertEquals(emptyList<Throwable>(), errors.toList())
        assertEquals(ThreadCount * Repeats, results.size)
        assertEquals(setOf("1,234.50" + "1 234"), results.toSet())
    }

    private companion object {
        const val ThreadCount = 4
        const val Repeats = 200
    }
}
