package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Score
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Тесты меряют ширину, строки и выравнивание: без нативной графики Robolectric меряет текст фиктивно.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScoreCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val ranked = PreviewData.rankedWithMisses.copy(
        accuracy = 0.9228,
        pp = 398.71,
        missedNotes = 2,
        badCuts = 0,
        modifiers = listOf("PM"),
    )

    private var shown by mutableStateOf(ranked)
    private var cardWidth by mutableStateOf(PHONE)
    private var fontScale by mutableStateOf(1f)
    private var shapes by mutableStateOf<BlStatsShapes>(SkewedShapes)

    private fun Score.withMisses(count: Int): Score =
        copy(fullCombo = false, missedNotes = count, badCuts = 0, bombCuts = 0, wallsHit = 0)

    private fun show(score: Score = ranked, detail: String? = null, onClick: (() -> Unit)? = null) {
        shown = score
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    // Белая подложка: сквозь полупрозрачную плашку она видна, чёрная карточка её закрывает.
                    Box(Modifier.width(cardWidth).background(Color.White).testTag(BACKDROP)) {
                        ScoreCard(score = shown, detail = detail, onClick = onClick)
                    }
                }
            }
        }
    }

    private fun node(text: String): SemanticsNodeInteraction =
        composeRule.onNodeWithText(text, useUnmergedTree = true)

    private fun bounds(text: String): DpRect = node(text).getUnclippedBoundsInRoot()

    private fun baseline(text: String): Float =
        (bounds(text).top + node(text).getAlignmentLinePosition(FirstBaseline)).value

    private fun divider(): DpRect =
        composeRule.onNodeWithTag(CardDividerTag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun badge(): DpRect = composeRule
        .onNodeWithContentDescription("Expert, 7.40 stars", useUnmergedTree = true)
        .getUnclippedBoundsInRoot()

    private fun assertNoText(part: String) {
        composeRule.onAllNodes(hasText(part, substring = true), useUnmergedTree = true).assertCountEquals(0)
    }

    private fun assertAtStart(text: String) =
        assertEquals("left of $text", PADDING.value, bounds(text).left.value, TOLERANCE)

    private fun assertAtEnd(text: String) =
        assertEquals("right of $text", (PHONE - PADDING).value, bounds(text).right.value, TOLERANCE)

    private fun assertCentred(text: String) {
        val rect = bounds(text)
        assertEquals("centre of $text", PHONE.value / 2, (rect.left.value + rect.right.value) / 2, TOLERANCE)
    }

    private fun assertOneRow(vararg texts: String) {
        val baselines = texts.map(::baseline)
        assertTrue("baselines of ${texts.toList()}: $baselines", baselines.max() - baselines.min() <= TOLERANCE)
    }

    @Test
    fun `numbers sit under the header`() {
        show()

        val divider = divider()
        assertTrue("divider ${divider.top}, badge ${badge()}", divider.top >= badge().bottom)
        // Обложка декоративная, без описания: её низ — отступ шапки плюс сама обложка.
        assertTrue("divider ${divider.top} is over the cover", divider.top >= VERTICAL_PADDING + COVER)
        assertTrue(divider.top >= bounds("The Electric Swing Circus · Nixie.Korten").bottom)
        listOf("92.28%", "398.71pp", "2 misses").forEach {
            assertTrue("$it starts above the divider", bounds(it).top >= divider.bottom)
        }
    }

    @Test
    fun `accuracy, pp and misses share a row`() {
        show()

        assertOneRow("92.28%", "398.71pp", "2 misses")
        assertAtStart("92.28%")
        assertCentred("398.71pp")
        assertAtEnd("2 misses")
    }

    @Test
    fun `without pp the middle is empty and misses stay at the right edge`() {
        show(ranked.copy(pp = 0.0))

        assertNoText("pp")
        assertOneRow("92.28%", "2 misses")
        assertAtEnd("2 misses")
    }

    @Test
    fun `full combo shows FC at the right edge and keeps pp centred`() {
        show(ranked.copy(fullCombo = true, missedNotes = 0))

        assertOneRow("92.28%", "398.71pp", "FC")
        assertCentred("398.71pp")
        assertAtEnd("FC")
        composeRule.onNodeWithContentDescription("Full combo", useUnmergedTree = true).assertExists()
        assertNoText("miss")
    }

    @Test
    @Config(qualifiers = "uk-rUA-w800dp-h800dp")
    fun `english miss forms do not follow the Ukrainian system`() {
        show(ranked.withMisses(21))
        node("21 misses").assertExists()

        shown = ranked.withMisses(1)
        node("1 miss").assertExists()
    }

    @Test
    fun `sort detail sits under the numbers at the right edge`() {
        show(detail = "#3 on the map")

        val numbersBottom = listOf("92.28%", "398.71pp", "2 misses").maxOf { bounds(it).bottom.value }
        assertTrue(bounds("#3 on the map").top.value >= numbersBottom)
        assertAtEnd("#3 on the map")
        val cardBottom = composeRule.onNodeWithTag(BACKDROP).getUnclippedBoundsInRoot().bottom
        assertTrue(bounds("#3 on the map").bottom <= cardBottom - VERTICAL_PADDING + SLACK)
        assertWhole(node("#3 on the map").textLayout(), "detail")
    }

    @Test
    fun `badge and modifiers stay whole with a long title`() {
        val modifiers = listOf("FS", "PM", "DA", "GN", "SC")
        show(ranked.copy(map = PreviewData.unrankedLongTitle.map, modifiers = modifiers))

        listOf(LARGE_FONT, HUGE_FONT).forEach { scale ->
            fontScale = scale
            cardWidth = WIDE
            composeRule.waitForIdle()
            val fullWidth = badge().width
            cardWidth = PHONE
            composeRule.waitForIdle()

            assertEquals("badge at $scale", fullWidth.value, badge().width.value, TOLERANCE)
            assertWhole(node("Expert · 7.40★").textLayout(), "badge at $scale")
            assertWhole(node("FS PM DA GN SC").textLayout(), "modifiers at $scale")
            val right = bounds("FS PM DA GN SC").right
            assertTrue("modifiers leave the card at $scale: $right", right <= PHONE - PADDING + SLACK)
        }
    }

    @Test
    fun `stars move to their own line on a 320 dp screen at font scale 2`() {
        fontScale = HUGE_FONT
        cardWidth = 288.dp
        show(ranked.copy(difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = 10.2, ranked = true)))

        val layout = node("Expert+ · 10.20★").textLayout()
        assertEquals("Expert+\n10.20★", layout.layoutInput.text.text)
        assertWhole(layout, "badge")
    }

    @Test
    fun `values stay whole at large fonts`() {
        assertValuesStayWhole()
    }

    /** Число не рвётся и не обрезается: не помещается в ряд — переносится значение целиком. */
    private fun assertValuesStayWhole() {
        val accuracy = "100.00%"
        val pp = "888.88pp"
        val misses = "123 misses"
        show(ranked.withMisses(123).copy(accuracy = 1.0, pp = 888.88))

        listOf(SkewedShapes, PillShapes).forEach { shape ->
            listOf(LARGE_FONT, HUGE_FONT).forEach { scale ->
                shapes = shape
                fontScale = scale
                composeRule.waitForIdle()
                val context = "at $scale, inset ${shape.cardContentInset}"

                val nodes = listOf(accuracy, pp, misses).map {
                    composeRule.onNodeWithText(it, substring = true, useUnmergedTree = true)
                }
                nodes.forEach {
                    val layout = it.textLayout()
                    assertEquals("$context: '${layout.layoutInput.text.text}' is broken", 1, layout.lineCount)
                    assertWhole(layout, context)
                }
                val rects = nodes.map { it.getUnclippedBoundsInRoot() }
                rects.forEachIndexed { index, rect ->
                    val edge = PADDING + shape.cardContentInset
                    assertTrue("$context: $rect leaves the card", rect.left >= edge - SLACK)
                    assertTrue("$context: $rect leaves the card", rect.right <= PHONE - edge + SLACK)
                    rects.drop(index + 1).forEach { other ->
                        assertFalse("$context: $rect overlaps $other", rect.overlaps(other))
                    }
                }
                // При крупнейшем шрифте втроём не помещаются: иначе перенос здесь не проверяется.
                if (scale == HUGE_FONT) {
                    assertTrue("$context: nothing wrapped, $rects", rects.last().top >= rects.first().bottom)
                }
            }
        }
    }

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    /** Текст показан целиком: ни обрезки, ни многоточия, ни строк за краем узла. */
    private fun assertWhole(layout: TextLayoutResult, context: String) {
        val text = layout.layoutInput.text.text
        val lastLine = layout.lineCount - 1
        assertEquals("$context: '$text' is cut", text.length, layout.getLineEnd(lastLine))
        assertFalse("$context: '$text' is ellipsized", (0..lastLine).any(layout::isLineEllipsized))
        (0..lastLine).forEach { line ->
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("$context: '$text' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        }
        val bottom = layout.getLineBottom(lastLine)
        assertTrue("$context: '$text' is $bottom px high in ${layout.size.height}", bottom <= layout.size.height)
    }

    private fun DpRect.overlaps(other: DpRect): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom

    @Test
    fun `clickable card opens the score and reads as one node`() {
        var clicks = 0
        show(onClick = { clicks++ })

        composeRule.onNode(hasClickAction())
            .assert(hasText("Empires"))
            .assert(hasText("92.28%"))
            .assert(hasText("398.71pp"))
            .assert(hasText("2 misses"))
            .assert(hasContentDescription("Expert, 7.40 stars"))
            .performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `card without a click action also reads as one node`() {
        show()

        composeRule.onNodeWithText("92.28%")
            .assert(hasText("Empires"))
            .assert(hasText("2 misses"))
            .assertHasNoClickAction()
    }

    @Test
    fun `card is a see-through plate`() {
        show()

        val pixels = composeRule.onNodeWithTag(BACKDROP).captureToImage().toPixelMap()
        // Середина верхнего поля: текста там нет, а у карточки со свечением здесь чёрный центр.
        val middle = pixels[pixels.width / 2, pixels.height / 40]
        assertTrue("card is opaque: $middle", middle.luminance() > SEE_THROUGH_LUMINANCE)
    }

    /** Заглушка строк поиска и подписок: их строки остались карточками со свечением высотой 80 dp. */
    @Test
    fun `score card skeleton stays a glow card without a divider`() {
        // Блик шиммера анимируется бесконечно: часы двигаем сами.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.width(PHONE).background(Color.White).testTag(BACKDROP)) { ScoreCardSkeleton() }
            }
        }

        val backdrop = composeRule.onNodeWithTag(BACKDROP)
        assertEquals(ROW_SKELETON_HEIGHT.value, backdrop.getUnclippedBoundsInRoot().height.value, TOLERANCE)
        composeRule.onAllNodes(hasTestTag(CardDividerTag), useUnmergedTree = true).assertCountEquals(0)
        val pixels = backdrop.captureToImage().toPixelMap()
        // Середина верхнего поля карточки со свечением чёрная и непрозрачная.
        assertEquals(Color.Black, pixels[pixels.width / 2, pixels.height / 40])
    }

    @Test
    fun `score plate skeleton has the divider and the height of the card`() {
        var skeleton by mutableStateOf(false)
        // Блик шиммера анимируется бесконечно: часы двигаем сами.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.width(PHONE).testTag(BACKDROP)) {
                    if (skeleton) ScorePlateSkeleton() else ScoreCard(score = ranked)
                }
            }
        }
        val backdrop = composeRule.onNodeWithTag(BACKDROP)
        val cardHeight = backdrop.getUnclippedBoundsInRoot().height
        val cardDivider = divider().top

        skeleton = true
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()

        assertEquals(cardDivider.value, divider().top.value, SKELETON_TOLERANCE)
        assertEquals(cardHeight.value, backdrop.getUnclippedBoundsInRoot().height.value, SKELETON_TOLERANCE)
    }

    private companion object {
        const val BACKDROP = "backdrop"
        const val TOLERANCE = 1f
        const val SKELETON_TOLERANCE = 2f
        const val SEE_THROUGH_LUMINANCE = 0.3f
        const val LARGE_FONT = 1.3f
        const val HUGE_FONT = 2f
        val SLACK: Dp = 0.5.dp
        val PADDING = 12.dp
        val VERTICAL_PADDING = 8.dp
        val COVER = 56.dp
        val WIDE = 600.dp
        val ROW_SKELETON_HEIGHT = 80.dp

        /** Ширина карточки на телефоне 360 dp с отступами списка. */
        val PHONE = 328.dp
    }
}
