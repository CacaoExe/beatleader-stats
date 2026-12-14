package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WidgetWeeklyChangeTest {
    private val profile = WidgetState.Profile(
        name = "Alice",
        pp = "9,120.50",
        rank = "#8,450",
        ppChange = WidgetChange("+70.50", WidgetTrend.Up, "70.50"),
        rankChange = WidgetChange("+150", WidgetTrend.Up, "150"),
    )

    // Ширина прежнего Medium; высоты хватает на PP и ранг столбиком, имя, аватар и недельное изменение.
    private val medium = DpSize(180.dp, 150.dp)
    private val large = DpSize(250.dp, 190.dp)
    private val largeText = WidgetConfig(textSize = WidgetTextSize.Large)

    private fun parts(
        state: WidgetState.Profile = profile,
        size: DpSize = medium,
        config: WidgetConfig = WidgetConfig(),
        fontScale: Float = 1f,
    ) = weeklyChangeParts(state, widgetLayout(config, state, size, fontScale), fontScale)

    @Test
    fun `the default size puts pp, rank and one label into a single row`() {
        assertEquals(
            listOf(
                WidgetChangePart.Pp(WidgetChange("+70.50", WidgetTrend.Up, "70.50")),
                WidgetChangePart.Rank("150", WidgetTrend.Up),
                WidgetChangePart.ThisWeek,
            ),
            parts(),
        )
    }

    @Test
    fun `this week appears once per row and always last`() {
        for (size in listOf(medium, large)) {
            val parts = parts(size = size)

            assertEquals(1, parts.count { it == WidgetChangePart.ThisWeek })
            assertEquals(WidgetChangePart.ThisWeek, parts.last())
        }
    }

    @Test
    fun `a tiny widget shows no weekly change and so no label`() {
        assertEquals(emptyList<WidgetChangePart>(), parts(size = DpSize(98.dp, 93.dp)))
    }

    @Test
    fun `a wide strip measures the room left beside the values, not the whole width`() {
        val pp = WidgetChangePart.Pp(WidgetChange("+70.50", WidgetTrend.Up, "70.50"))

        assertEquals(listOf(pp), parts(size = DpSize(393.dp, 93.dp)))
    }

    @Test
    fun `the width of the real size decides, not a size class`() {
        val narrow = DpSize(120.dp, 200.dp)
        val wide = DpSize(400.dp, 200.dp)

        assertEquals(listOf(WidgetChangePart.Pp(profile.ppChange!!)), parts(size = narrow))
        assertEquals(3, parts(size = wide).size)
    }

    @Test
    fun `the switch off hides the whole row`() {
        assertEquals(emptyList<WidgetChangePart>(), parts(config = WidgetConfig(showWeeklyChange = false)))
    }

    @Test
    fun `a drop keeps the sign on pp and loses it on the rank amount`() {
        val state = profile.copy(
            ppChange = WidgetChange("−3.20", WidgetTrend.Down, "3.20"),
            rankChange = WidgetChange("−12", WidgetTrend.Down, "12"),
        )

        assertEquals(
            listOf(
                WidgetChangePart.Pp(WidgetChange("−3.20", WidgetTrend.Down, "3.20")),
                WidgetChangePart.Rank("12", WidgetTrend.Down),
                WidgetChangePart.ThisWeek,
            ),
            parts(state),
        )
    }

    @Test
    fun `no change is flat and still labelled`() {
        val state = profile.copy(
            ppChange = WidgetChange("0.00", WidgetTrend.Flat, "0.00"),
            rankChange = WidgetChange("0", WidgetTrend.Flat, "0"),
        )

        assertEquals(
            listOf(
                WidgetChangePart.Pp(WidgetChange("0.00", WidgetTrend.Flat, "0.00")),
                WidgetChangePart.Rank("0", WidgetTrend.Flat),
                WidgetChangePart.ThisWeek,
            ),
            parts(state),
        )
    }

    @Test
    fun `a missing rank or pp change leaves the other one with the label`() {
        assertEquals(
            listOf(WidgetChangePart.Pp(WidgetChange("+70.50", WidgetTrend.Up, "70.50")), WidgetChangePart.ThisWeek),
            parts(profile.copy(rankChange = null)),
        )
        assertEquals(
            listOf(WidgetChangePart.Rank("150", WidgetTrend.Up), WidgetChangePart.ThisWeek),
            parts(profile.copy(ppChange = null)),
        )
    }

    @Test
    fun `large text in the default size drops the rank first so nothing is cut`() {
        val pp = WidgetChangePart.Pp(WidgetChange("+70.50", WidgetTrend.Up, "70.50"))

        assertEquals(listOf(pp, WidgetChangePart.ThisWeek), parts(config = largeText))
    }

    @Test
    fun `when even the label does not fit only the pp change stays and never a lone label`() {
        val state = profile.copy(ppChange = WidgetChange("+12,345.67", WidgetTrend.Up, "12,345.67"))

        val parts = parts(state, config = largeText)

        assertEquals(listOf(WidgetChangePart.Pp(WidgetChange("+12,345.67", WidgetTrend.Up, "12,345.67"))), parts)
        assertTrue(WidgetChangePart.ThisWeek !in parts)
    }

    @Test
    fun `the large size has more width, so the full row survives long numbers`() {
        val state = profile.copy(
            ppChange = WidgetChange("+1,234.56", WidgetTrend.Up, "1,234.56"),
            rankChange = WidgetChange("+1,234", WidgetTrend.Up, "1,234"),
        )

        assertEquals(3, parts(state, large).size)
    }

    @Test
    fun `the default size keeps the full row at the normal font scale`() {
        val state = profile.copy(
            ppChange = WidgetChange("+24.32", WidgetTrend.Up, "24.32"),
            rankChange = WidgetChange("+12", WidgetTrend.Up, "12"),
        )

        assertEquals(3, parts(state, fontScale = 1f).size)
    }

    @Test
    fun `a bigger system font drops the rank in the default size, not a digit of it`() {
        val state = profile.copy(
            ppChange = WidgetChange("+24.32", WidgetTrend.Up, "24.32"),
            rankChange = WidgetChange("+12", WidgetTrend.Up, "12"),
        )
        val expected = listOf(WidgetChangePart.Pp(state.ppChange!!), WidgetChangePart.ThisWeek)

        val tall = DpSize(180.dp, 220.dp)

        assertEquals(expected, parts(state, tall, fontScale = 1.15f))
        assertEquals(expected, parts(state, tall, fontScale = 1.3f))
    }
}
