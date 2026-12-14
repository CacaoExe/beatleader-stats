package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class WidgetLayoutTest {
    private val full = WidgetState.Profile(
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
    private val everything = WidgetConfig(showSkillTriangle = true, showLastScore = true)

    // Ячейки лаунчера на Xiaomi (экран 393 dp): ~98x93 dp на ячейку.
    private val oneByOne = DpSize(98.dp, 93.dp)
    private val twoByOne = DpSize(196.dp, 93.dp)
    private val fourByOne = DpSize(393.dp, 93.dp)
    private val threeByTwo = DpSize(294.dp, 190.dp)
    private val fourByThree = DpSize(393.dp, 279.dp)

    private val allOptions = WidgetOption.entries.toSet() - WidgetOption.Stacked

    private fun budget(size: DpSize) = size.height.value - 2 * WIDGET_PADDING.value

    /** Высота показанных строк, посчитанная заново по флагам, а не взятая из самой раскладки. */
    @Suppress("CyclomaticComplexMethod")
    private fun height(layout: WidgetLayout, fontScale: Float): Float {
        fun line(sp: Float) = sp * fontScale * 1.2f
        val sizes = layout.textSizes
        if (layout.shape == WidgetShape.Strip) {
            return maxOf(
                line(layout.ppSp),
                if (layout.showAvatar) AVATAR_SIZE.value else 0f,
                if (layout.showName) line(sizes.body) else 0f,
            )
        }
        var total = line(layout.ppSp) * if (layout.showRank && layout.stacked) 2 else 1
        if (layout.showHeader) {
            total += maxOf(
                if (layout.showAvatar) AVATAR_SIZE.value else 0f,
                if (layout.showName) line(sizes.body) else 0f,
                if (layout.showCountry) line(sizes.caption) else 0f,
            )
        }
        if (layout.shape == WidgetShape.Regular) {
            if (layout.showWeeklyChange) total += line(sizes.caption)
            if (layout.showExtras) {
                total += SMALL_GAP.value + maxOf(
                    if (layout.showSkillTriangle) TRIANGLE_SIZE.value else 0f,
                    if (layout.showLastScore) maxOf(COVER_SIZE.value, 2 * line(sizes.caption)) else 0f,
                )
            }
            if (layout.showUpdatedAt) {
                total += maxOf(REFRESH_SIZE.value, line(sizes.caption)) + 2 * REFRESH_PADDING.value
            }
        }
        return total
    }

    private fun shown(layout: WidgetLayout) = buildSet {
        if (layout.showAvatar) add(WidgetOption.Avatar)
        if (layout.showName) add(WidgetOption.Name)
        if (layout.showCountry) add(WidgetOption.Country)
        if (layout.showWeeklyChange) add(WidgetOption.WeeklyChange)
        if (layout.showSkillTriangle) add(WidgetOption.SkillTriangle)
        if (layout.showLastScore) add(WidgetOption.LastScore)
        if (layout.showUpdatedAt) add(WidgetOption.UpdatedAt)
    }

    @Test
    fun `the shape follows the real size`() {
        assertEquals(WidgetShape.Tiny, widgetShape(oneByOne))
        assertEquals(WidgetShape.Regular, widgetShape(twoByOne))
        assertEquals(WidgetShape.Strip, widgetShape(fourByOne))
        assertEquals(WidgetShape.Regular, widgetShape(threeByTwo))
        assertEquals(WidgetShape.Regular, widgetShape(fourByThree))
    }

    @Test
    fun `a tiny widget shows only the pp and reports everything else as hidden`() {
        val layout = widgetLayout(everything, full, oneByOne)

        assertEquals(WidgetShape.Tiny, layout.shape)
        assertTrue(shown(layout).isEmpty())
        assertFalse(layout.showRank)
        assertEquals(allOptions, layout.hidden)
    }

    @Test
    fun `the tiny pp shrinks until the text fits the width`() {
        val layout = widgetLayout(everything, full, oneByOne)

        assertTrue(layout.ppSp < layout.textSizes.value)
        assertTrue(layout.ppSp >= layout.textSizes.caption)
    }

    @Test
    fun `two by one falls back to side by side and keeps the name, then drops what lacks height`() {
        val layout = widgetLayout(everything, full, twoByOne)

        assertTrue(layout.showName && layout.showRank && !layout.stacked)
        assertFalse(layout.showWeeklyChange || layout.showUpdatedAt || layout.showExtras)
        val lost = setOf(WidgetOption.WeeklyChange, WidgetOption.SkillTriangle, WidgetOption.UpdatedAt)
        assertTrue(layout.hidden.containsAll(lost + WidgetOption.LastScore))
    }

    @Test
    fun `a roomier two row widget keeps the header and weekly change but not the update time or extras`() {
        val layout = widgetLayout(everything, full, DpSize(250.dp, 110.dp))

        assertTrue(layout.showAvatar && layout.showName && layout.showCountry && layout.showWeeklyChange)
        assertTrue(layout.showRank)
        assertEquals(
            setOf(WidgetOption.UpdatedAt, WidgetOption.SkillTriangle, WidgetOption.LastScore),
            layout.hidden,
        )
    }

    @Test
    fun `four by one is a single strip with avatar, name, pp, rank and weekly change`() {
        val layout = widgetLayout(everything, full, fourByOne)

        assertEquals(WidgetShape.Strip, layout.shape)
        assertTrue(layout.showAvatar && layout.showName && layout.showRank && layout.showWeeklyChange)
        assertFalse(layout.showCountry || layout.showUpdatedAt || layout.showExtras)
        assertEquals(
            setOf(
                WidgetOption.Country,
                WidgetOption.SkillTriangle,
                WidgetOption.LastScore,
                WidgetOption.UpdatedAt,
            ),
            layout.hidden,
        )
    }

    @Test
    fun `a strip drops the avatar before the rank when the width runs out`() {
        val layout = widgetLayout(everything, full, DpSize(230.dp, 90.dp))

        assertEquals(WidgetShape.Strip, layout.shape)
        assertTrue(layout.showName)
        assertTrue(layout.showRank)
        assertTrue(layout.showAvatar.not() && WidgetOption.Avatar in layout.hidden)
    }

    @Test
    fun `three by two and four by three show everything that is switched on`() {
        for (size in listOf(threeByTwo, fourByThree)) {
            val layout = widgetLayout(everything, full, size)

            assertEquals(allOptions, shown(layout), "$size")
            assertTrue(layout.hidden.isEmpty(), "$size")
        }
    }

    @Test
    fun `large text at three by two hides rows instead of clipping them`() {
        val config = everything.copy(textSize = WidgetTextSize.Large)

        val layout = widgetLayout(config, full, threeByTwo, fontScale = 1.3f)

        assertTrue(layout.hidden.isNotEmpty())
        assertTrue(height(layout, 1.3f) <= budget(threeByTwo))
    }

    @Test
    fun `rows appear in priority order as the widget grows`() {
        var previous = emptySet<WidgetOption>()
        val chain = listOf(
            WidgetOption.Name,
            WidgetOption.Avatar,
            WidgetOption.Country,
            WidgetOption.WeeklyChange,
            WidgetOption.UpdatedAt,
            WidgetOption.SkillTriangle,
            WidgetOption.LastScore,
        )
        // От 100 dp высоты и при ширине 300 dp виджет достаточно широк для всех строк, но не вытянут в полосу.
        for (height in 100..320 step 4) {
            val layout = widgetLayout(everything, full, DpSize(300.dp, height.dp))
            val shown = shown(layout)

            chain.zipWithNext().forEach { (higher, lower) ->
                assertTrue(lower !in shown || higher in shown, "$lower without $higher at $height")
            }
            assertTrue(shown.containsAll(previous), "rows disappear when the widget grows at $height")
            previous = shown
        }
        assertEquals(allOptions, previous)
    }

    @Test
    fun `options hidden for lack of data are not reported`() {
        val bare = full.copy(ppChange = null, rankChange = null, country = null, skills = null, lastScore = null)
        val noUpdate = bare.copy(updatedAt = null)

        assertTrue(widgetLayout(everything, noUpdate, fourByThree).hidden.isEmpty())
        assertEquals(
            setOf(WidgetOption.Avatar, WidgetOption.Name),
            widgetLayout(everything, noUpdate, oneByOne).hidden,
        )
        assertFalse(WidgetOption.Country in widgetLayout(everything, bare, twoByOne).hidden)
    }

    @Test
    fun `a disabled option is not reported as hidden`() {
        val config = everything.copy(showAvatar = false, showUpdatedAt = false)

        val hidden = widgetLayout(config, full, oneByOne).hidden

        assertFalse(WidgetOption.Avatar in hidden || WidgetOption.UpdatedAt in hidden)
        assertTrue(WidgetOption.Name in hidden)
    }

    @Test
    fun `without a loaded profile nothing is reported hidden and nothing optional is shown`() {
        val layout = widgetLayout(everything, null, oneByOne)

        assertTrue(layout.hidden.isEmpty())
        assertFalse(layout.showCountry || layout.showWeeklyChange || layout.showExtras || layout.showUpdatedAt)
    }

    @Test
    fun `stacked values fall back to side by side when the height is short, and say so`() {
        val config = WidgetConfig(arrangement = WidgetArrangement.Stacked, textSize = WidgetTextSize.Large)

        val roomy = widgetLayout(config, full, DpSize(180.dp, 140.dp))
        val short = widgetLayout(config, full, DpSize(270.dp, 100.dp))

        assertTrue(roomy.stacked && WidgetOption.Stacked !in roomy.hidden)
        assertFalse(short.stacked)
        assertTrue(short.showRank)
        assertTrue(WidgetOption.Stacked in short.hidden)
    }

    @Test
    fun `side by side values stack when the width is short, and say so`() {
        val layout = widgetLayout(WidgetConfig(), full, DpSize(150.dp, 200.dp))

        assertTrue(layout.stacked)
        assertTrue(layout.showRank)
        assertTrue(WidgetOption.Stacked in layout.hidden)
        assertFalse(widgetLayout(WidgetConfig(), full, DpSize(250.dp, 200.dp)).stacked)
    }

    @Test
    fun `the rank is dropped when it fits neither beside nor under the pp, and the pp shrinks to fit`() {
        val size = DpSize(110.dp, 70.dp)

        val layout = widgetLayout(WidgetConfig(), full, size)

        assertFalse(layout.showRank)
        assertFalse(layout.rankInHeader)
        assertTrue(layout.ppSp < layout.textSizes.value)
        val ppWidth = (chars(full.pp) + PP_SUFFIX_CHARS) * layout.ppSp * BOLD_CHAR_EM
        assertTrue(ppWidth <= size.width.value - 2 * WIDGET_PADDING.value)
    }

    @Test
    fun `toggles switch their rows off`() {
        val config = WidgetConfig(
            showAvatar = false,
            showName = false,
            showCountry = false,
            showWeeklyChange = false,
            showUpdatedAt = false,
        )

        val layout = widgetLayout(config, full, fourByThree)

        assertFalse(layout.showHeader)
        assertFalse(layout.showWeeklyChange || layout.showUpdatedAt)
        assertTrue(layout.hidden.isEmpty())
    }

    @Test
    fun `text size scales every size and arrangement and alignment pass through`() {
        val small = widgetLayout(WidgetConfig(textSize = WidgetTextSize.Small), full, fourByThree)
        val large = widgetLayout(
            WidgetConfig(
                textSize = WidgetTextSize.Large,
                arrangement = WidgetArrangement.Stacked,
                alignment = WidgetAlignment.End,
            ),
            full,
            fourByThree,
        )

        assertEquals(17f, small.textSizes.value, 0.001f)
        assertEquals(24f, large.textSizes.value, 0.001f)
        assertTrue(large.stacked)
        assertEquals(WidgetAlignment.End, large.alignment)
        assertFalse(small.stacked)
    }
}
