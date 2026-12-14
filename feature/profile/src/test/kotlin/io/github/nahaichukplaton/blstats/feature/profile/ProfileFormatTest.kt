package io.github.nahaichukplaton.blstats.feature.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

class ProfileFormatTest {
    private val en = Locale.US

    @Test
    fun `rank has a hash and a thousands separator`() {
        assertEquals("#8,960", ProfileFormat.rank(8960, en))
        assertEquals("#41", ProfileFormat.rank(41, en))
    }

    @Test
    fun `rank change is positive when the rank number went down`() {
        // Неделю назад был 8974, сейчас 8960 — поднялся на 14 мест.
        assertEquals(Change("+14", Trend.Up), ProfileFormat.rankChange(current = 8960, lastWeek = 8974, en))
        assertEquals(Change("−20", Trend.Down), ProfileFormat.rankChange(current = 9000, lastWeek = 8980, en))
        assertEquals(Change("0", Trend.Flat), ProfileFormat.rankChange(current = 9000, lastWeek = 9000, en))
    }

    @Test
    fun `rank change is unknown when there is no last week rank`() {
        assertNull(ProfileFormat.rankChange(current = 9000, lastWeek = 0, en))
    }

    @Test
    fun `pp change is the difference with last week`() {
        assertEquals(Change("+19.40", Trend.Up), ProfileFormat.ppChange(current = 8952.285, lastWeek = 8932.887, en))
        assertEquals(Change("−10.00", Trend.Down), ProfileFormat.ppChange(current = 100.0, lastWeek = 110.0, en))
        assertEquals(Change("0.00", Trend.Flat), ProfileFormat.ppChange(current = 100.0, lastWeek = 100.0, en))
    }

    @Test
    fun `tiny pp change that rounds to zero is flat`() {
        assertEquals(Change("0.00", Trend.Flat), ProfileFormat.ppChange(current = 100.001, lastWeek = 100.0, en))
    }
}
