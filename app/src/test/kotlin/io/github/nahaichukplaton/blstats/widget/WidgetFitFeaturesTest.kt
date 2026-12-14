package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.time.Instant

/** Проверки по размерам с телефона: полоса 3x1, узкие 2x1 и 2x3, 1x1, большой виджет. */
class WidgetFitFeaturesTest {
    private val player = WidgetState.Profile(
        name = "Opponent",
        pp = "9,083.81",
        rank = "#8,725",
        ppChange = WidgetChange("+24.32", WidgetTrend.Up, "24.32"),
        rankChange = WidgetChange("+12", WidgetTrend.Up, "12"),
        country = "UA #210",
        skills = SkillValues(acc = 6100.0, tech = 820.0, pass = 2200.0),
        lastScore = WidgetLastScore(1, "Some Song", null, "90.37%", "305.53"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )

    @Test
    fun `a strip that cannot fit the rank shows no avatar either`() {
        val layout = widgetLayout(WidgetConfig(), player, DpSize(200.dp, 78.dp))

        assertEquals(WidgetShape.Strip, layout.shape)
        assertFalse(layout.showRank)
        assertFalse(layout.showAvatar)
    }

    @Test
    fun `the last score drops the pp from its stats line before the line is cut`() {
        val layout = widgetLayout(WidgetConfig(showLastScore = true), player, DpSize(150.dp, 262.dp))

        assertTrue(layout.showLastScore)
        assertFalse(layout.lastScorePp)
    }

    @Test
    fun `the last score keeps both stats when there is room`() {
        val layout = widgetLayout(WidgetConfig(showLastScore = true), player, DpSize(294.dp, 190.dp))

        assertTrue(layout.showLastScore && layout.lastScorePp)
    }

    @Test
    fun `the last score is hidden whole when even the accuracy does not fit`() {
        val config = WidgetConfig(showLastScore = true, showSkillTriangle = true)

        val layout = widgetLayout(config, player, DpSize(150.dp, 262.dp))

        assertFalse(layout.showLastScore)
        assertTrue(WidgetOption.LastScore in layout.hidden)
    }

    @Test
    fun `one by one is allowed by the widget description`() {
        val xml = File("src/main/res/xml/blstats_widget_info.xml").readText()

        fun dp(attribute: String) = Regex("""android:$attribute="(\d+)dp"""").find(xml)!!.groupValues[1].toInt()

        assertTrue(dp("minResizeWidth") <= 98)
        assertTrue(dp("minResizeHeight") <= 93)
    }

    @Test
    fun `a big widget with few rows scales the values up, a full one keeps the base size`() {
        val roomy = widgetLayout(WidgetConfig(), player, WidgetPreviewSize.Large.size)
        val full = widgetLayout(
            WidgetConfig(showSkillTriangle = true, showLastScore = true),
            player,
            DpSize(294.dp, 190.dp),
        )

        assertTrue(roomy.ppSp > roomy.textSizes.value)
        assertTrue(roomy.ppSp <= roomy.textSizes.value * 1.6f + 0.01f)
        assertTrue(roomy.nameSp > roomy.textSizes.body)
        assertEquals(full.textSizes.value, full.ppSp, 0.001f)
        assertEquals(full.textSizes.body, full.nameSp, 0.001f)
    }

    @Test
    fun `a narrow widget puts the rank next to the name`() {
        val size = DpSize(150.dp, 78.dp)

        val layout = widgetLayout(WidgetConfig(), player, size)

        assertTrue(layout.showName && layout.showRank && layout.rankInHeader)
        assertEquals(
            WidgetArrangementNotice.RankInHeader,
            widgetSizeHints(WidgetConfig(), player, size, 1f).arrangement,
        )
    }

    @Test
    fun `a roomy widget keeps the rank in the values`() {
        assertFalse(widgetLayout(WidgetConfig(), player, DpSize(294.dp, 190.dp)).rankInHeader)
    }

    @Test
    fun `a tiny widget drops the unit and uses the room for a bigger number`() {
        val layout = widgetLayout(WidgetConfig(), player, DpSize(98.dp, 93.dp))

        assertEquals(WidgetShape.Tiny, layout.shape)
        assertFalse(layout.showPpUnit)
        assertTrue(layout.ppSp > 16.5f)
    }

    @Test
    fun `other shapes keep the unit`() {
        assertTrue(widgetLayout(WidgetConfig(), player, DpSize(294.dp, 190.dp)).showPpUnit)
    }

    @Test
    fun `a switched off option that would fit is reported`() {
        val hints = widgetSizeHints(WidgetConfig(), player, WidgetPreviewSize.Large.size, 1f)

        assertTrue(WidgetOption.SkillTriangle in hints.fits)
        assertTrue(WidgetOption.LastScore in hints.fits)
        assertFalse(WidgetOption.Name in hints.fits)
    }

    @Test
    fun `an option that would not fit or is already on is not reported`() {
        val small = widgetSizeHints(WidgetConfig(), player, WidgetPreviewSize.Small.size, 1f)
        val on = widgetSizeHints(WidgetConfig(showSkillTriangle = true), player, WidgetPreviewSize.Large.size, 1f)

        assertTrue(small.fits.isEmpty())
        assertFalse(WidgetOption.SkillTriangle in on.fits)
    }

    @Test
    fun `an option that would push another row out is not reported as fitting`() {
        // Недельное изменение встало бы само, но вытеснило бы время обновления.
        val size = DpSize(200.dp, 140.dp)
        val config = WidgetConfig(showWeeklyChange = false, showUpdatedAt = true)

        val withWeekly = widgetLayout(config.copy(showWeeklyChange = true), player, size)
        val without = widgetLayout(config, player, size)
        val hints = widgetSizeHints(config, player, size, 1f)

        assertTrue(withWeekly.showWeeklyChange)
        assertFalse(withWeekly.showUpdatedAt)
        assertTrue(without.showUpdatedAt)
        assertFalse(WidgetOption.WeeklyChange in hints.fits)
    }

    @Test
    fun `an option that would cut the last score down to its accuracy is not reported as fitting`() {
        val size = DpSize(200.dp, 220.dp)
        val config = WidgetConfig(showLastScore = true, showSkillTriangle = false)

        val without = widgetLayout(config, player, size)
        val with = widgetLayout(config.copy(showSkillTriangle = true), player, size)
        val hints = widgetSizeHints(config, player, size, 1f)

        assertTrue(without.showLastScore && without.lastScorePp)
        assertTrue(with.showSkillTriangle && with.showLastScore && !with.lastScorePp)
        assertFalse(WidgetOption.SkillTriangle in hints.fits)
    }

    @Test
    fun `a strip shrinks the values to get the rank in and keeps the size when there is room`() {
        val tight = widgetLayout(WidgetConfig(), player, DpSize(243.dp, 78.dp))
        val roomy = widgetLayout(WidgetConfig(), player, DpSize(360.dp, 90.dp))

        assertTrue(tight.showRank)
        assertTrue(tight.ppSp < tight.textSizes.value)
        assertTrue(tight.ppSp >= MIN_PP_SP)
        assertTrue(roomy.showRank && roomy.showAvatar)
        assertEquals(roomy.textSizes.value, roomy.ppSp, 0.001f)
    }

    @Test
    fun `a one by one of a real phone uses a narrow padding and drops the decimals to stay readable`() {
        val layout = widgetLayout(WidgetConfig(), player, DpSize(58.dp, 78.dp))

        assertEquals(WidgetShape.Tiny, layout.shape)
        assertEquals(TINY_PADDING, layout.padding)
        assertFalse(layout.ppDecimals)
        assertEquals("9,083", layout.ppNumber(player.pp))
        assertTrue(layout.ppSp >= 14f)
    }

    @Test
    fun `a roomy one by one keeps the decimals`() {
        val layout = widgetLayout(WidgetConfig(), player, DpSize(98.dp, 93.dp))

        assertTrue(layout.ppDecimals)
        assertEquals(player.pp, layout.ppNumber(player.pp))
    }

    @Test
    fun `only a number with two decimals loses them`() {
        assertEquals("9,083", ppWithoutDecimals("9,083.81"))
        assertEquals("9.083", ppWithoutDecimals("9.083,81"))
        assertEquals("9,083", ppWithoutDecimals("9,083"))
    }

    @Test
    fun `only the tiny shape uses the narrow padding`() {
        assertEquals(WIDGET_PADDING, widgetLayout(WidgetConfig(), player, DpSize(150.dp, 78.dp)).padding)
        assertEquals(WIDGET_PADDING, widgetLayout(WidgetConfig(), player, DpSize(243.dp, 171.dp)).padding)
    }
}
