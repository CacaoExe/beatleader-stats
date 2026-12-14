package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

private const val LONG_SONG = "An Extremely Long Song Name That Does Not Fit Beside The Cover At All"
private val SHORT_UP = WidgetChange("+60.10", WidgetTrend.Up, "60.10")
private val SHORT_DOWN = WidgetChange("\u22125.30", WidgetTrend.Down, "5.30")
private val LONG_UP = WidgetChange("+1,234.56", WidgetTrend.Up, "1,234.56")
private val LONG_DOWN = WidgetChange("\u22121,000.00", WidgetTrend.Down, "1,000.00")

/**
 * Checks the compare fit estimates against real text measurement in the real widget: every text the layout keeps is
 * whole (not clipped, not wrapped) and inside the padding of the Glance output (`GlanceRemoteViews`, what the preview
 * and the launcher show). LEGACY Robolectric measures text with a stub, hence NATIVE (see `testing.md`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h900dp")
class CompareWidgetPreviewFitTest {
    private val baseContext: Context = ApplicationProvider.getApplicationContext()
    private val long = CompareWidgetState.Ready(
        a = ComparePlayer("1", "LongPlayerName", "12,345.67", "#123,456", weeklyPp = LONG_UP),
        b = ComparePlayer("2", "AnotherLongName", "11,000.00", "#223,456", weeklyPp = LONG_DOWN),
        ppDifference = WidgetChange("+1,345.67", WidgetTrend.Up, "1,345.67"),
        leader = CompareSide.A,
        wins = "123 : 117",
        opponentId = "2",
        meId = "1",
        lastScore = null,
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val short = long.copy(
        a = ComparePlayer("1", "Alice", "9,120.50", "#8,450", weeklyPp = SHORT_UP),
        b = ComparePlayer("2", "Bob", "8,800.10", "#9,001", weeklyPp = SHORT_DOWN),
        ppDifference = WidgetChange("+320.40", WidgetTrend.Up, "320.40"),
        wins = "23 : 17",
        lastScore = CompareLastScore(
            scoreId = 1,
            song = "Song",
            coverUrl = null,
            opponentAccuracy = "97.12%",
            mine = CompareMyScore.Played("96.40%", WidgetChange("−0.72%", WidgetTrend.Down, "0.72%")),
        ),
    )
    private val sizes = listOf(
        DpSize(58.dp, 78.dp),
        DpSize(98.dp, 93.dp),
        DpSize(110.dp, 60.dp),
        DpSize(150.dp, 78.dp),
        DpSize(180.dp, 90.dp),
        DpSize(243.dp, 78.dp),
        DpSize(270.dp, 180.dp),
        DpSize(360.dp, 90.dp),
        DpSize(360.dp, 270.dp),
        DpSize(150.dp, 171.dp),
    )

    private val longSong = short.copy(lastScore = short.lastScore?.copy(song = LONG_SONG))
    private val songSizes = listOf(DpSize(150.dp, 171.dp), DpSize(243.dp, 171.dp), DpSize(150.dp, 262.dp))

    private var layout: CompareLayout? = null

    @Suppress("CyclomaticComplexMethod")
    private fun shownTexts(context: Context, state: CompareWidgetState.Ready, layout: CompareLayout) = buildList {
        val diff = compareDiffText(context, state, layout)
        when (layout.shape) {
            CompareShape.Tiny -> add(if (layout.tinyWins) checkNotNull(state.wins) else diff)
            CompareShape.Narrow, CompareShape.Strip, CompareShape.Regular -> {
                if (layout.showPpDifference) add(diff)
                if (layout.showWins) add(checkNotNull(state.wins))
            }
        }
        if (layout.shape == CompareShape.Strip || layout.shape == CompareShape.Regular) {
            if (layout.showNames) addAll(listOf(state.a.name, state.b.name))
        }
        if (layout.shape == CompareShape.Regular) {
            if (layout.showPp) {
                addAll(listOf(state.a, state.b).map { context.getString(R.string.widget_pp, it.pp) })
            }
            if (layout.showWeekly) {
                listOfNotNull(state.a.weeklyPp, state.b.weeklyPp).forEach {
                    add(changePartText(context, WidgetChangePart.Pp(it)))
                    if (layout.weeklyLabel) add(changePartText(context, WidgetChangePart.ThisWeek))
                }
            }
            if (layout.showRanks) addAll(listOf(state.a.rank, state.b.rank))
            val score = state.lastScore
            if (layout.showLastScore && score != null) {
                add(layout.songText(score.song))
                val (line, diff) = compareScoreText(context, score, layout.scoreDetail)
                add(line)
                diff?.let { add(it) }
            }
        }
    }

    private fun check(size: DpSize, config: CompareWidgetConfig, fontScale: Float, state: CompareWidgetState.Ready) {
        val context = contextWithFontScale(baseContext, fontScale)
        val computed = compareLayout(config, state, size, fontScale)
        layout = computed
        val model = compareModel(context, state, config)
        val root = renderGlance(context, size) { CompareContent(model) }
        val label = "$size ${config.textSize} x$fontScale ${state.a.name}"
        val texts = shownTexts(context, state, computed)
        for (text in texts.distinct()) {
            val times = texts.count { it == text }
            assertTextFits(root, text, "$label pp ${computed.ppSp}sp", computed.padding.value, times)
        }
    }

    @Test
    fun `what the layout keeps is measured inside the preview at medium text`() {
        sizes.forEach { check(it, CompareWidgetConfig(), 1f, long) }
        sizes.forEach { check(it, CompareWidgetConfig(), 1f, short) }
    }

    @Test
    fun `it stays inside with large text`() {
        sizes.forEach { check(it, CompareWidgetConfig(textSize = WidgetTextSize.Large), 1f, long) }
    }

    @Test
    fun `it stays inside with a bigger system font`() {
        assertFontScaling(contextWithFontScale(baseContext, 1.3f), linear = false)
        sizes.forEach { check(it, CompareWidgetConfig(), 1.3f, long) }
    }

    // Android 13 и ниже масштабируют sp линейно, как и оценки раскладки; на SDK 35 крупный текст растёт меньше.
    @Test
    @Config(sdk = [33])
    fun `it stays inside with a bigger system font on linear font scaling`() {
        assertFontScaling(contextWithFontScale(baseContext, 1.3f), linear = true)
        sizes.forEach { check(it, CompareWidgetConfig(), 1.3f, long) }
        songSizes.forEach { check(it, CompareWidgetConfig(), 1.3f, longSong) }
    }

    @Test
    fun `regular and narrow show the phrase whole and a behind phrase too`() {
        val behind = long.copy(ppDifference = WidgetChange("\u22121,345.67", WidgetTrend.Down, "1,345.67"))
        listOf(1f, 1.3f).forEach { scale ->
            check(DpSize(270.dp, 180.dp), CompareWidgetConfig(), scale, long)
            assertTrue(checkNotNull(layout).diffPhrase)
            check(DpSize(270.dp, 180.dp), CompareWidgetConfig(), scale, behind)
            check(DpSize(180.dp, 90.dp), CompareWidgetConfig(), scale, short)
            assertEquals(scale == 1f, checkNotNull(layout).diffPhrase)
            check(DpSize(150.dp, 171.dp), CompareWidgetConfig(), scale, behind)
            val tied = long.copy(ppDifference = WidgetChange("0.00", WidgetTrend.Flat, "0.00"), leader = null)
            check(DpSize(270.dp, 180.dp), CompareWidgetConfig(), scale, tied)
            check(DpSize(180.dp, 90.dp), CompareWidgetConfig(), scale, tied)
        }
    }

    @Test
    fun `the weekly change is shown whole under each pp`() {
        listOf(1f, 1.3f).forEach { scale ->
            check(DpSize(270.dp, 180.dp), CompareWidgetConfig(), scale, long)
            assertTrue(checkNotNull(layout).showWeekly)
            check(DpSize(200.dp, 171.dp), CompareWidgetConfig(), scale, short)
            assertTrue(checkNotNull(layout).showWeekly)
        }
    }

    @Test
    fun `a player without a weekly change keeps the ranks on one line`() {
        val one = short.copy(a = short.a.copy(weeklyPp = null))
        check(DpSize(270.dp, 180.dp), CompareWidgetConfig(), 1f, one)
        assertTrue(checkNotNull(layout).showWeekly)

        val context = contextWithFontScale(baseContext, 1f)
        val root = renderGlance(context, DpSize(270.dp, 180.dp)) { CompareContent(compareModel(context, one)) }
        val ranks = listOf(one.a.rank, one.b.rank).map { rank ->
            root.textViews().single { it.text.toString() == rank }
        }
        assertEquals(boundsIn(ranks[0], root).top, boundsIn(ranks[1], root).top)
    }

    @Test
    fun `a wide strip keeps the names the difference and the wins`() {
        check(DpSize(360.dp, 90.dp), CompareWidgetConfig(), 1f, short)

        val layout = checkNotNull(layout)
        assertEquals(CompareShape.Strip, layout.shape)
        assertTrue(layout.showNames && layout.showPpDifference && layout.showWins)
    }

    @Test
    fun `a long song name is ellipsized to fit beside the cover`() {
        songSizes.forEach { check(it, CompareWidgetConfig(), 1f, longSong) }
        songSizes.forEach { check(it, CompareWidgetConfig(textSize = WidgetTextSize.Large), 1f, longSong) }
        songSizes.forEach { check(it, CompareWidgetConfig(), 1.3f, longSong) }
        val layout = checkNotNull(layout)
        assertTrue(layout.showLastScore)
        assertTrue(layout.songText(LONG_SONG).endsWith("…"))
    }
}
