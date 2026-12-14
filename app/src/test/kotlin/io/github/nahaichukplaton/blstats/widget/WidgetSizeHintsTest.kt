package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WidgetSizeHintsTest {
    private val bare = WidgetState.Profile(
        name = "Alice",
        pp = "9,120.50",
        rank = "#8,450",
        ppChange = null,
        rankChange = null,
    )
    private val everything = WidgetConfig(showSkillTriangle = true, showLastScore = true)

    @Test
    fun `nothing to warn about when everything fits`() {
        val hints = widgetSizeHints(everything, bare, WidgetPreviewSize.Large.size, 1f)

        assertEquals(emptyList<WidgetOption>(), hints.hiddenRows)
        assertNull(hints.arrangement)
    }

    @Test
    fun `a small size lists every switched on row in toggle order`() {
        val hints = widgetSizeHints(everything, bare, WidgetPreviewSize.Small.size, 1f)

        assertEquals(
            listOf(
                WidgetOption.Avatar,
                WidgetOption.Name,
                WidgetOption.Country,
                WidgetOption.WeeklyChange,
                WidgetOption.SkillTriangle,
                WidgetOption.LastScore,
                WidgetOption.UpdatedAt,
            ),
            hints.hiddenRows,
        )
    }

    @Test
    fun `rows the player has no data for are still judged against a full sample`() {
        // У игрока нет ни скора, ни треугольника, но размер всё равно не вместил бы их.
        val hints = widgetSizeHints(everything, bare, WidgetPreviewSize.Medium.size, 1f)

        assertEquals(true, WidgetOption.LastScore in hints.hiddenRows)
    }

    @Test
    fun `switched off rows are never listed`() {
        val config = WidgetConfig(showAvatar = false, showUpdatedAt = false)

        val hints = widgetSizeHints(config, bare, WidgetPreviewSize.Small.size, 1f)

        assertEquals(false, WidgetOption.Avatar in hints.hiddenRows || WidgetOption.UpdatedAt in hints.hiddenRows)
    }

    @Test
    fun `a missing profile is judged with a sample`() {
        val hints = widgetSizeHints(everything, WidgetState.Loading, WidgetPreviewSize.Small.size, 1f)

        assertEquals(true, WidgetOption.Name in hints.hiddenRows)
    }

    @Test
    fun `stacked values that had to go side by side are reported`() {
        val config = WidgetConfig(arrangement = WidgetArrangement.Stacked, textSize = WidgetTextSize.Large)

        val hints = widgetSizeHints(config, bare, DpSize(270.dp, 100.dp), 1f)

        assertEquals(WidgetArrangementNotice.SideBySide, hints.arrangement)
    }

    @Test
    fun `side by side values that had to stack are reported`() {
        val hints = widgetSizeHints(WidgetConfig(), bare, DpSize(150.dp, 200.dp), 1f)

        assertEquals(WidgetArrangementNotice.Stacked, hints.arrangement)
    }

    @Test
    fun `a dropped rank is reported`() {
        val hints = widgetSizeHints(WidgetConfig(), bare, DpSize(110.dp, 70.dp), 1f)

        assertEquals(WidgetArrangementNotice.RankHidden, hints.arrangement)
    }
}
