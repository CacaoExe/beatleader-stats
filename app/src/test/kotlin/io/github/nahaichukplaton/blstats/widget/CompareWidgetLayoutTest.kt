package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class CompareWidgetLayoutTest {
    private val up = WidgetChange("+60.10", WidgetTrend.Up, "60.10")
    private val down = WidgetChange("\u221212.30", WidgetTrend.Down, "12.30")
    private val ready = CompareWidgetState.Ready(
        a = ComparePlayer("1", "Alice", "9,120.50", "#8,450", weeklyPp = up),
        b = ComparePlayer("2", "Bob", "8,600.00", "#9,880", weeklyPp = down),
        ppDifference = WidgetChange("+520.50", WidgetTrend.Up, "520.50"),
        leader = CompareSide.A,
        wins = "23 : 17",
        opponentId = "2",
        meId = "1",
        lastScore = CompareLastScore(
            4,
            "Song",
            null,
            "97.12%",
            CompareMyScore.Played("96.40%", WidgetChange("−0.72%", WidgetTrend.Down, "0.72%")),
        ),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val long = ready.copy(
        a = ready.a.copy(name = "SomeVeryLongPlayerNm", pp = "12,345.67", rank = "#123,456"),
        b = ready.b.copy(name = "AnotherVeryLongName", pp = "12,000.00", rank = "#123,999"),
        ppDifference = WidgetChange("+1,234.56", WidgetTrend.Up, "1,234.56"),
    )
    private val everything = CompareWidgetConfig()

    private fun layout(
        w: Int,
        h: Int,
        data: CompareWidgetState.Ready? = ready,
        config: CompareWidgetConfig = everything,
        fontScale: Float = 1f,
    ) = compareLayout(config, data, DpSize(w.dp, h.dp), fontScale)

    @Test
    fun `sizes pick the shape`() {
        assertEquals(CompareShape.Tiny, compareShape(DpSize(58.dp, 78.dp)))
        assertEquals(CompareShape.Tiny, compareShape(DpSize(100.dp, 90.dp)))
        assertEquals(CompareShape.Narrow, compareShape(DpSize(150.dp, 78.dp)))
        assertEquals(CompareShape.Narrow, compareShape(DpSize(180.dp, 90.dp)))
        assertEquals(CompareShape.Strip, compareShape(DpSize(243.dp, 78.dp)))
        assertEquals(CompareShape.Strip, compareShape(DpSize(270.dp, 90.dp)))
        assertEquals(CompareShape.Regular, compareShape(DpSize(150.dp, 171.dp)))
        assertEquals(CompareShape.Regular, compareShape(DpSize(270.dp, 180.dp)))
    }

    @Test
    fun `a 1x1 shows only the pp difference without the unit`() {
        val layout = layout(100, 90)

        assertTrue(layout.showPpDifference)
        assertFalse(layout.showDiffUnit)
        assertFalse(layout.showNames || layout.showPp || layout.showWins || layout.showRanks || layout.showAvatars)
        assertFalse(layout.showLastScore || layout.showUpdatedAt)
    }

    @Test
    fun `a 1x1 shows the score when the difference is off`() {
        val layout = layout(100, 90, config = everything.copy(showPpDifference = false))

        assertTrue(layout.tinyWins)
        assertFalse(layout.showPpDifference)
    }

    @Test
    fun `a 2x1 shows the pp difference and the wins`() {
        val layout = layout(180, 90)

        assertTrue(layout.showPpDifference)
        assertTrue(layout.showWins)
        assertFalse(layout.showNames)
        assertFalse(layout.showPp)
        assertFalse(layout.showLastScore)
    }

    @Test
    fun `a regular widget always shows the difference as a phrase`() {
        val sizes = listOf(150 to 171, 200 to 171, 270 to 180, 360 to 270)
        for ((w, h) in sizes) {
            for (scale in listOf(1f, 1.3f)) {
                for (data in listOf(ready, long)) {
                    val l = layout(w, h, data = data, fontScale = scale)
                    assertEquals(CompareShape.Regular, l.shape)
                    assertTrue(l.showPpDifference && l.diffPhrase, "${w}x$h x$scale")
                }
            }
        }
    }

    @Test
    fun `a 2x1 shows the phrase when it fits the width and the signed number when it does not`() {
        assertEquals(CompareShape.Narrow, layout(110, 90).shape)
        assertTrue(layout(180, 90).diffPhrase)
        assertFalse(layout(110, 90, data = long, fontScale = 1.3f).diffPhrase)
    }

    @Test
    fun `a 1x1 and a strip keep the signed number`() {
        assertFalse(layout(100, 90).diffPhrase)
        assertFalse(layout(270, 90).diffPhrase)
    }

    @Test
    fun `the weekly change sits under the pp and goes before the wins`() {
        val full = layout(270, 180)

        assertTrue(full.showWeekly && full.weeklyLabel)
        assertTrue(full.showWins)
        assertFalse(layout(100, 90).showWeekly)
        assertFalse(layout(180, 90).showWeekly)
    }

    @Test
    fun `weekly goes before wins by priority when the height runs out`() {
        val heights = 100..200
        val onlyWeekly = heights.filter { layout(270, it).let { l -> l.showWeekly && !l.showWins } }
        val onlyWins = heights.filter { layout(270, it).let { l -> l.showWins && !l.showWeekly } }

        assertTrue(onlyWeekly.isNotEmpty(), "no height shows weekly without wins")
        assertTrue(onlyWins.isEmpty(), "wins shown without weekly at $onlyWins")
        assertTrue(CompareOption.Wins in layout(270, onlyWeekly.first()).hidden)
    }

    @Test
    fun `the label goes before the number when the column is narrow`() {
        val wide = layout(270, 180)
        val tight = layout(200, 171)

        assertTrue(wide.showWeekly && wide.weeklyLabel)
        assertTrue(tight.showWeekly && !tight.weeklyLabel)
    }

    @Test
    fun `a number that does not fit hides the row and counts it as hidden`() {
        val huge = WidgetChange("+1,234,567.89", WidgetTrend.Up, "1,234,567.89")
        // Высоты хватает на всё: строка пропадает только по ширине колонки (150 dp), PP игроков при этом показаны.
        val l = layout(150, 300, data = long.copy(a = long.a.copy(weeklyPp = huge)))

        assertTrue(l.showPp && l.showWins && l.showUpdatedAt)
        assertFalse(l.showWeekly)
        assertTrue(CompareOption.WeeklyChange in l.hidden)
    }

    @Test
    fun `no weekly data means no row and nothing hidden`() {
        val none = ready.copy(a = ready.a.copy(weeklyPp = null), b = ready.b.copy(weeklyPp = null))
        val l = layout(270, 180, data = none)

        assertFalse(l.showWeekly)
        assertFalse(CompareOption.WeeklyChange in l.hidden)
        assertFalse(layout(270, 180, config = everything.copy(showWeeklyChange = false)).showWeekly)
    }

    @Test
    fun `a 3x1 shows the names and the pp difference`() {
        val layout = layout(270, 90)

        assertTrue(layout.showPpDifference)
        assertTrue(layout.showNames)
        assertFalse(layout.showLastScore)
        assertFalse(layout.showUpdatedAt)
    }

    @Test
    fun `a 3x1 with long names keeps the difference and drops the names whole`() {
        val layout = layout(270, 90, data = long)

        assertTrue(layout.showPpDifference)
        assertFalse(layout.showNames)
        assertTrue(CompareOption.Names in layout.hidden)
    }

    @Test
    fun `a roomy widget shows everything`() {
        val layout = layout(360, 270)

        assertTrue(layout.showHeader && layout.showAvatars && layout.showNames && layout.showPp)
        assertTrue(layout.showRanks && layout.showPpDifference && layout.showWins)
        assertTrue(layout.showLastScore && layout.showUpdatedAt)
        assertEquals(CompareScoreDetail.Full, layout.scoreDetail)
        assertTrue(layout.hidden.isEmpty())
    }

    @Test
    fun `when height runs out the lower priorities go and nothing below a missed one is added`() {
        // Высота 100: после отступов 76 dp. Разница, имена и PP входят, счёт уже нет, и ниже него ничего.
        val layout = layout(300, 100)

        assertTrue(layout.showPpDifference && layout.showNames && layout.showPp)
        assertFalse(layout.showWeekly)
        assertFalse(layout.showWins || layout.showRanks || layout.showAvatars || layout.showLastScore)
        assertFalse(layout.showUpdatedAt)
        assertEquals(
            setOf(
                CompareOption.WeeklyChange,
                CompareOption.Wins,
                CompareOption.Ranks,
                CompareOption.Avatars,
                CompareOption.LastScore,
                CompareOption.UpdatedAt,
            ),
            layout.hidden,
        )
    }

    @Test
    fun `a missing cache comparison hides the wins row without reporting it as hidden`() {
        val layout = layout(360, 270, data = ready.copy(wins = null))

        assertFalse(layout.showWins)
        assertFalse(CompareOption.Wins in layout.hidden)
    }

    @Test
    fun `nothing is shown for a toggle that is off`() {
        val config = everything.copy(showNames = false, showLastScore = false, showUpdatedAt = false)

        val layout = layout(360, 270, config = config)

        assertFalse(layout.showNames || layout.showLastScore || layout.showUpdatedAt)
        assertTrue(layout.hidden.isEmpty())
    }

    @Test
    fun `the last score gets shorter before it disappears`() {
        val full = layout(270, 180)
        val narrow = layout(150, 171)

        assertEquals(CompareScoreDetail.Full, full.scoreDetail)
        assertTrue(!narrow.showLastScore || narrow.scoreDetail != CompareScoreDetail.Full)
    }

    @Test
    fun `the estimated content never exceeds the widget`() {
        val sizes = listOf(
            58 to 78, 98 to 93, 110 to 60, 150 to 78, 180 to 90, 243 to 78, 270 to 90, 360 to 90,
            150 to 171, 150 to 262, 243 to 171, 270 to 180, 360 to 270,
        )
        for ((w, h) in sizes) {
            for (data in listOf(ready, long)) {
                for (fontScale in listOf(1f, 1.3f)) {
                    val layout = layout(w, h, data, fontScale = fontScale)
                    val budget = h - 2 * layout.padding.value
                    val message = "$w x $h x$fontScale: ${layout.contentHeightDp} > $budget"
                    assertTrue(layout.contentHeightDp <= budget + 0.5f, message)
                }
            }
        }
    }

    @Test
    fun `no data shows nothing and hides nothing`() {
        val layout = layout(270, 180, data = null)

        assertFalse(layout.showNames || layout.showPpDifference)
        assertTrue(layout.hidden.isEmpty())
    }

    @Test
    fun `a short song is kept whole and a long one is ellipsized to the room beside the cover`() {
        val layout = layout(150, 171)

        assertEquals("Song", layout.songText("Song"))
        val cut = layout.songText("An Extremely Long Song Name That Never Fits Here")
        assertTrue(cut.endsWith("\u2026"))
        assertTrue(chars(cut) <= layout.songMaxChars)
        assertTrue(cut.length < 20)
    }

    @Test
    fun `the song room grows with the widget width`() {
        assertTrue(layout(243, 171).songMaxChars > layout(150, 171).songMaxChars)
    }
}
