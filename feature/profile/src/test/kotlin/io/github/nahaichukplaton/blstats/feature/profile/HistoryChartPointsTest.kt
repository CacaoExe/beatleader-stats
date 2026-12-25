package io.github.nahaichukplaton.blstats.feature.profile

import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Locale

class HistoryChartPointsTest {
    private fun point(day: Long, rank: Int, pp: Double) = RankHistoryPoint(
        timestamp = Instant.ofEpochSecond(1_790_000_000 + day * 86_400),
        pp = pp,
        rank = rank,
        countryRank = 1,
        averageRankedAccuracy = 0.8,
    )

    // Первые дни после регистрации: ранга ещё нет, API отдаёт 0.
    private val history = listOf(
        point(day = 0, rank = 0, pp = 0.0),
        point(day = 1, rank = 0, pp = 0.0),
        point(day = 2, rank = 54_000, pp = 1200.0),
        point(day = 3, rank = 31_000, pp = 3400.0),
    )

    @Test
    fun `rank chart skips days without a rank`() {
        assertEquals(history.drop(2), history.chartPoints(ChartMode.Rank))
    }

    @Test
    fun `pp chart keeps every day because zero pp is a real value`() {
        assertEquals(history, history.chartPoints(ChartMode.Pp))
    }

    @Test
    fun `rank is plotted negated so that better is higher and pp as is`() {
        val point = point(day = 2, rank = 54_000, pp = 1200.0)

        assertEquals(-54_000.0, point.chartValue(ChartMode.Rank))
        assertEquals(1200.0, point.chartValue(ChartMode.Pp))
    }

    @Test
    fun `date label is the month and the day in UTC`() {
        val lateEvening = point(day = 0, rank = 1, pp = 1.0).copy(timestamp = Instant.parse("2026-11-07T23:59:00Z"))

        assertEquals("Nov 7", lateEvening.dateLabel(Locale.ENGLISH))
    }

    @Test
    fun `spoken chart values match the axis labels`() {
        val point = point(day = 2, rank = 54_000, pp = 1200.4)

        assertEquals("#54,000", point.chartLabel(ChartMode.Rank, Locale.US))
        assertEquals("1,200", point.chartLabel(ChartMode.Pp, Locale.US))
    }
}
