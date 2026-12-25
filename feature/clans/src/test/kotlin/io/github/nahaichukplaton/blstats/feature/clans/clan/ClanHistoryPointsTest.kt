package io.github.nahaichukplaton.blstats.feature.clans.clan

import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Locale

class ClanHistoryPointsTest {
    private fun point(time: String, captured: Int = 1) = ClanHistoryPoint(
        timestamp = Instant.parse(time),
        pp = 1_000.5,
        capturedMapsCount = captured,
        rankedPoolPercentCaptured = 0.1,
    )

    @Test
    fun `missing days leave a gap`() {
        // 22 декабря точки нет, время вокруг полуночи гуляет.
        val points = listOf(
            point("2026-12-20T00:02:00Z"),
            point("2026-12-21T00:03:05Z"),
            point("2026-12-22T23:58:00Z"),
            point("2026-12-24T00:04:09Z"),
        )

        assertEquals(listOf(0, 1, 3, 4), points.chartPoints().map { it.day })
        assertEquals(points, points.chartPoints().map { it.point })
    }

    @Test
    fun `the last point of a day wins`() {
        val points = listOf(point("2026-12-20T00:02:00Z", captured = 1), point("2026-12-20T03:00:00Z", captured = 2))

        assertEquals(listOf(2), points.chartPoints().map { it.point.capturedMapsCount })
    }

    @Test
    fun `axis dates start from the nearest midnight`() {
        listOf("2026-12-19T23:58:00Z", "2026-12-20T00:02:00Z").forEach { first ->
            val points = listOf(point(first), point("2026-12-22T00:01:00Z")).chartPoints()

            assertEquals(listOf("Dec 20", "Dec 22"), points.map { points.dateLabel(it.day, Locale.ENGLISH) }, first)
        }
    }

    @Test
    fun `no history gives no points`() {
        assertEquals(emptyList<ClanChartPoint>(), emptyList<ClanHistoryPoint>().chartPoints())
    }

    @Test
    fun `value depends on the mode`() {
        val point = point("2026-12-20T00:02:00Z", captured = 207)

        assertEquals(207.0, point.chartValue(ClanHistoryMode.Captured))
        assertEquals(1_000.5, point.chartValue(ClanHistoryMode.Pp))
    }

    @Test
    fun `axis bounds are multiples of a round step`() {
        assertEquals(ClanChartAxis(min = 100.0, max = 350.0, step = 50.0), chartAxis(104.0, 321.0))
        assertEquals(ClanChartAxis(min = 482_000.0, max = 484_000.0, step = 500.0), chartAxis(482_100.0, 483_900.0))
    }

    @Test
    fun `a narrow range keeps whole labels`() {
        assertEquals(ClanChartAxis(min = 207.0, max = 209.0, step = 1.0), chartAxis(207.0, 209.0))
        assertEquals(ClanChartAxis(min = 10.0, max = 11.0, step = 1.0), chartAxis(10.2, 10.6))
    }

    @Test
    fun `a flat line is in the middle and zero stays at the bottom`() {
        assertEquals(ClanChartAxis(min = 206.0, max = 208.0, step = 1.0), chartAxis(207.0, 207.0))
        assertEquals(ClanChartAxis(min = 0.0, max = 1.0, step = 1.0), chartAxis(0.0, 0.0))
    }
}
