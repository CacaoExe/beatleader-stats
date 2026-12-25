package io.github.nahaichukplaton.blstats.core.designsystem.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.Locale

class MonthDayTest {
    @Test
    fun `month goes before the day and the day has no leading zero`() {
        assertEquals("Nov 7", formatMonthDay(LocalDate.of(2026, 11, 7), Locale.ENGLISH))
        assertEquals("Oct 23", formatMonthDay(LocalDate.of(2026, 10, 23), Locale.ENGLISH))
        assertEquals("Jan 1", formatMonthDay(LocalDate.of(2027, 1, 1), Locale.US))
    }
}
