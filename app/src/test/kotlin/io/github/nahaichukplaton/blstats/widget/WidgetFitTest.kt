package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/** Раскладка не режет ничего: ни по высоте, ни по ширине, и на длинных данных. */
class WidgetFitTest {
    private val normal = WidgetState.Profile(
        name = "Alice",
        pp = "9,120.50",
        rank = "#8,450",
        ppChange = WidgetChange("+70.50", WidgetTrend.Up, "70.50"),
        rankChange = WidgetChange("+150", WidgetTrend.Up, "150"),
        country = "UA #210",
        skills = SkillValues(acc = 6100.0, tech = 820.0, pass = 2200.0),
        lastScore = WidgetLastScore(1, "Song", null, "96.42%", "312.40"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val wide = normal.copy(
        name = "SomeVeryLongPlayerNm",
        pp = "12,345.67",
        rank = "#123,456",
        ppChange = WidgetChange("+1,234.56", WidgetTrend.Up, "1,234.56"),
        rankChange = WidgetChange("+1,234", WidgetTrend.Up, "1,234"),
        country = "UA #12,210",
    )
    private val everything = WidgetConfig(showSkillTriangle = true, showLastScore = true)

    private val sizes = listOf(
        DpSize(110.dp, 60.dp),
        DpSize(120.dp, 70.dp),
        DpSize(98.dp, 93.dp),
        DpSize(196.dp, 93.dp),
        DpSize(150.dp, 60.dp),
        DpSize(280.dp, 56.dp),
        DpSize(360.dp, 60.dp),
        DpSize(393.dp, 93.dp),
        DpSize(180.dp, 110.dp),
        DpSize(294.dp, 186.dp),
        DpSize(393.dp, 279.dp),
    )

    private fun padding(size: DpSize) =
        if (widgetShape(size) == WidgetShape.Tiny) TINY_PADDING.value else WIDGET_PADDING.value

    private fun contentWidth(size: DpSize) = size.width.value - 2 * padding(size)

    private fun contentHeight(size: DpSize) = size.height.value - 2 * padding(size)

    private fun cases() = sizes.flatMap { size ->
        listOf(normal, wide).flatMap { profile ->
            WidgetTextSize.entries.flatMap { textSize ->
                listOf(0.85f, 1f, 1.3f, 2f).flatMap { fontScale ->
                    WidgetArrangement.entries.map { arrangement ->
                        Case(size, profile, everything.copy(textSize = textSize, arrangement = arrangement), fontScale)
                    }
                }
            }
        }
    }

    private class Case(val size: DpSize, val profile: WidgetState.Profile, val config: WidgetConfig, val scale: Float) {
        val label get() = "$size ${profile.name} ${config.textSize} x$scale ${config.arrangement}"
    }

    private fun Case.layout() = widgetLayout(config, profile, size, scale)

    private fun text(chars: Float, sp: Float, scale: Float, em: Float = CHAR_EM) = chars * sp * scale * em

    @Test
    fun `the pp is never wider than the content unless it is already at the smallest size`() {
        for (case in cases()) {
            val layout = case.layout()
            val suffix = if (layout.showPpUnit) PP_SUFFIX_CHARS else 0f
            val width = text(chars(layout.ppNumber(case.profile.pp)) + suffix, layout.ppSp, case.scale, BOLD_CHAR_EM)

            assertTrue(
                layout.ppSp <= MIN_PP_SP + 0.01f || width <= contentWidth(case.size) + 0.01f,
                "${case.label}: pp $width in ${contentWidth(case.size)}",
            )
        }
    }

    @Test
    fun `the content is never taller than the widget`() {
        for (case in cases()) {
            val layout = case.layout()

            assertTrue(layout.contentHeightDp <= contentHeight(case.size) + 0.01f, case.label)
        }
    }

    @Test
    fun `a shown name and header fit the width`() {
        for (case in cases()) {
            val layout = case.layout()
            if (layout.shape != WidgetShape.Regular || !layout.showName) continue
            val sizes = layout.textSizes
            var header = text(chars(case.profile.name), sizes.body, case.scale, BOLD_CHAR_EM)
            var parts = 1
            if (layout.showAvatar) {
                header += AVATAR_SIZE.value
                parts++
            }
            if (layout.showCountry) {
                header += text(chars(case.profile.country.orEmpty()), sizes.caption, case.scale)
                parts++
            }
            header += (parts - 1) * SMALL_GAP.value

            assertTrue(header <= contentWidth(case.size) + 0.01f, "${case.label}: header $header")
        }
    }

    @Test
    fun `a strip row fits the width and the weekly change fits what is left`() {
        for (case in cases()) {
            val layout = case.layout()
            if (layout.shape != WidgetShape.Strip) continue
            val sizes = layout.textSizes
            var used = text(chars(case.profile.pp) + PP_SUFFIX_CHARS, layout.ppSp, case.scale, BOLD_CHAR_EM)
            if (layout.showName) {
                used += text(chars(case.profile.name), sizes.body, case.scale, BOLD_CHAR_EM) + SMALL_GAP.value
            }
            if (layout.showRank) {
                used += WIDGET_PADDING.value + text(chars(case.profile.rank), layout.ppSp, case.scale, BOLD_CHAR_EM)
            }
            if (layout.showAvatar) used += AVATAR_SIZE.value + SMALL_GAP.value
            val parts = weeklyChangeParts(case.profile, layout, case.scale)
            if (layout.showWeeklyChange) used += SMALL_GAP.value + widthDp(parts, sizes.caption * case.scale)

            assertTrue(used <= contentWidth(case.size) + 0.01f, "${case.label}: row $used")
        }
    }

    @Test
    fun `a shown weekly change fits the width it was given`() {
        for (case in cases()) {
            val layout = case.layout()
            if (!layout.showWeeklyChange) continue
            val parts = weeklyChangeParts(case.profile, layout, case.scale)

            assertTrue(
                widthDp(parts, layout.textSizes.caption * case.scale) <= layout.weeklyWidthDp + 0.01f,
                case.label,
            )
        }
    }

    @Test
    fun `a strip with large text at the lowest height still fits its row`() {
        val config = everything.copy(textSize = WidgetTextSize.Large)

        val layout = widgetLayout(config, normal, DpSize(360.dp, 56.dp), fontScale = 1.3f)

        assertEquals(WidgetShape.Strip, layout.shape)
        assertTrue(layout.contentHeightDp <= 32.01f)
    }

    @Test
    fun `a name that did not fit the height stops the rank as well`() {
        val config = WidgetConfig(textSize = WidgetTextSize.Large)

        val layout = widgetLayout(config, normal, DpSize(150.dp, 70.dp), fontScale = 1.3f)

        assertFalse(layout.showName)
        assertFalse(layout.showRank)
    }

    @Test
    fun `a name wider than the widget is hidden whole and reported`() {
        val layout = widgetLayout(everything, wide, DpSize(110.dp, 100.dp))

        assertFalse(layout.showName)
        assertTrue(WidgetOption.Name in layout.hidden)
    }

    @Test
    fun `the update time is hidden when the widget is too narrow for it`() {
        val layout = widgetLayout(everything, normal, DpSize(110.dp, 250.dp))

        assertFalse(layout.showUpdatedAt)
        assertTrue(WidgetOption.UpdatedAt in layout.hidden)
    }
}
