package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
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
import io.github.nahaichukplaton.blstats.core.designsystem.component.CardDividerTag
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Все тесты здесь меряют ширину, строки или выравнивание: без нативной графики Robolectric меряет текст
// фиктивно (пустая строка выходит ниже непустой, переносов нет).
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** A точнее на 9,7 п. п., даёт на 87,96 PP больше и ошибается на 16 раз меньше. */
    private val first = SampleData.scores[1].withMistakes(2).copy(accuracy = 0.9228, pp = 398.71)
    private val second = SampleData.scores[3].withMistakes(18).copy(accuracy = 0.8259, pp = 310.75)

    private var rowWidth by mutableStateOf(WIDE)
    private var fontScale by mutableStateOf(FONT_SCALE)
    private var stars = 8.4
    private var buttonShapes by mutableStateOf(SkewedShapes)

    private fun Score.withMistakes(count: Int): Score =
        copy(fullCombo = false, missedNotes = count, badCuts = 0, bombCuts = 0, wallsHit = 0)

    private fun show(
        width: Dp,
        scoreA: Score? = first,
        scoreB: Score? = second,
        shapes: BlStatsShapes = SkewedShapes,
        onCompareStats: () -> Unit = {},
    ) {
        rowWidth = width
        buttonShapes = shapes
        val any = checkNotNull(scoreA ?: scoreB)
        val map = MapComparison(
            map = any.map.copy(name = MAP_NAME),
            difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = stars, ranked = true),
            scoreA = scoreA,
            scoreB = scoreB,
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                BlStatsTheme(shapes = buttonShapes) {
                    Box(Modifier.width(rowWidth).background(Color.Gray)) {
                        MapRow(
                            map = map,
                            nameA = "Alice",
                            nameB = "Bob",
                            highlightOptions = emptyList(),
                            onCompareStats = onCompareStats,
                            onOpenHighlight = {},
                        )
                    }
                }
            }
        }
    }

    private fun badge(): DpRect {
        val node = composeRule.onNodeWithContentDescription("Expert+, 8.40 stars")
        node.assertIsDisplayed()
        return node.getUnclippedBoundsInRoot()
    }

    private fun cover(): DpRect =
        composeRule.onNodeWithContentDescription("Cover of $MAP_NAME").getUnclippedBoundsInRoot()

    private fun bounds(text: String): DpRect =
        composeRule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private val DpRect.centreX: Float get() = (left.value + right.value) / 2

    private val DpRect.centreY: Float get() = (top.value + bottom.value) / 2

    private fun labelNode(): SemanticsNodeInteraction =
        composeRule.onNode(BUTTON_LABELS.map(::hasText).reduce { a, b -> a or b }, useUnmergedTree = true)

    private fun label(): DpRect = labelNode().getUnclippedBoundsInRoot()

    private fun cell(name: String): SemanticsNodeInteraction =
        composeRule.onNode(hasContentDescription("$name:", substring = true))

    @Test
    fun `badge keeps its full width`() {
        show(WIDE)
        val wideBadge = badge()

        rowWidth = PHONE
        composeRule.waitForIdle()

        assertEquals(wideBadge.width, badge().width)
    }

    private fun assertLevel(texts: List<String>) {
        val tops = texts.map { bounds(it).top.value }
        assertTrue("tops of $texts: $tops", tops.max() - tops.min() <= LEVEL_TOLERANCE)
    }

    @Test
    fun `each metric row is level across the two columns`() {
        show(PHONE)

        ROWS.forEach(::assertLevel)
        ROWS.zipWithNext { upper, lower ->
            assertTrue("$lower is not under $upper", bounds(lower.first()).top >= bounds(upper.first()).bottom)
        }
    }

    @Test
    fun `numbers are not clickable and keep their spoken description`() {
        show(PHONE)

        listOf("Alice", "Bob").forEach { cell(it).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick)) }
        cell("Alice").assert(hasContentDescription("Alice: 92.28%, better result, 398.71pp, 2 misses"))
        cell("Bob").assert(hasContentDescription("Bob: 82.59%, 310.75pp, 18 misses"))
    }

    @Test
    fun `values of A hug the left edge and values of B the right edge`() {
        show(PHONE, scoreA = first.copy(fullCombo = true, missedNotes = 0), scoreB = second)

        val inset = bounds("92.28%").left
        // Короткое «FC» стоит у того же края, что и широкие цифры: значит, это выравнивание, а не ширина.
        listOf("92.28%", "398.71pp", "FC").forEach {
            assertEquals(it, inset.value, bounds(it).left.value, LEVEL_TOLERANCE)
        }
        val right = bounds("82.59%").right
        listOf("82.59%", "310.75pp", "18 misses").forEach {
            assertEquals(it, right.value, bounds(it).right.value, LEVEL_TOLERANCE)
        }
        assertEquals("same inset", inset.value, (PHONE - right).value, LEVEL_TOLERANCE)
        assertTrue("A is not at the card edge: $inset", inset.value in 0f..MAX_EDGE_INSET)
    }

    @Test
    fun `short values of B also end at the right edge`() {
        show(PHONE, scoreA = first, scoreB = second.copy(fullCombo = true, missedNotes = 0))

        val right = bounds("82.59%").right
        listOf("310.75pp", "FC").forEach { assertEquals(it, right.value, bounds(it).right.value, LEVEL_TOLERANCE) }
    }

    @Test
    fun `unplayed second side keeps its dash at the right edge level with the percent`() {
        show(PHONE, scoreB = null)

        assertEquals(bounds("92.28%").top.value, bounds("—").top.value, LEVEL_TOLERANCE)
        assertEquals(bounds("92.28%").left.value, (PHONE - bounds("—").right).value, LEVEL_TOLERANCE)
    }

    @Test
    fun `unplayed first side puts the dash at the left edge and keeps B at the right`() {
        show(PHONE, scoreA = null)

        val right = bounds("82.59%").right
        assertEquals(bounds("82.59%").top.value, bounds("—").top.value, LEVEL_TOLERANCE)
        assertEquals((PHONE - right).value, bounds("—").left.value, LEVEL_TOLERANCE)
        listOf("310.75pp", "18 misses").forEach {
            assertEquals(it, right.value, bounds(it).right.value, LEVEL_TOLERANCE)
        }
    }

    @Test
    fun `compare button reports the click`() {
        var clicks = 0
        show(PHONE, onCompareStats = { clicks++ })

        composeRule.onNodeWithText("Compare stats").assertHasClickAction().performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `compare button is there when only one player played the map`() {
        var clicks = 0
        show(PHONE, scoreB = null, onCompareStats = { clicks++ })

        composeRule.onNodeWithText("Compare stats").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `compare button stands between the columns in the middle of the card at normal font`() {
        fontScale = 1f
        show(PHONE)

        AllShapes.forEach { shapes ->
            buttonShapes = shapes
            composeRule.waitForIdle()

            val label = label()
            assertEquals(PHONE.value / 2, label.centreX, LEVEL_TOLERANCE)
            assertTrue("label ${label.right} runs into A", label.left > bounds("398.71pp").right)
            assertTrue("label ${label.left} runs into B", label.right < bounds("310.75pp").left)
            val numbers = ROWS.flatten().map(::bounds)
            val top = numbers.minOf { it.top.value }
            val bottom = numbers.maxOf { it.bottom.value }
            assertTrue("label is not beside the numbers: $label", label.centreY in top..bottom)
        }
    }

    @Test
    fun `compare button drops under the numbers when it does not fit between them`() {
        fontScale = 2f
        show(PHONE)

        val label = label()
        assertTrue("label ${label.top} is not under the numbers", label.top >= bounds("2 misses").bottom)
        assertTrue("label ${label.top} is not under the numbers", label.top >= bounds("18 misses").bottom)
        assertEquals(PHONE.value / 2, label.centreX, LEVEL_TOLERANCE)
    }

    @Test
    fun `stats sit under the header`() {
        show(PHONE)

        val badge = badge()
        val cover = cover()
        ROWS.first().forEach { percent ->
            val top = bounds(percent).top
            assertTrue("$percent top $top, badge bottom ${badge.bottom}", top >= badge.bottom)
            assertTrue("$percent top $top, cover bottom ${cover.bottom}", top >= cover.bottom)
        }
    }

    @Test
    fun `divider spans the whole card even when the shape insets the content`() {
        show(PHONE, shapes = PillShapes)

        assertTrue("pill shapes lost their inset", PillShapes.cardContentInset > 0.dp)
        val divider = composeRule.onNodeWithTag(CardDividerTag, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(0f, divider.left.value, LEVEL_TOLERANCE)
        assertEquals(PHONE.value, divider.right.value, LEVEL_TOLERANCE)
        assertEquals(1f, divider.height.value, 0.5f)
        assertTrue("divider ${divider.top}, cover ${cover().bottom}", divider.top >= cover().bottom)
        assertTrue("divider ${divider.bottom}", divider.bottom <= bounds(ROWS.first().first()).top)
    }

    private fun textOf(node: SemanticsNode): String? =
        node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

    private val isNumber = SemanticsMatcher("is a number or the badge, not the name or the button") { node ->
        val text = textOf(node)
        !text.isNullOrEmpty() && text != MAP_NAME && text !in BUTTON_LABELS
    }

    private fun nodes(matcher: SemanticsMatcher): List<SemanticsNodeInteraction> {
        val found = composeRule.onAllNodes(matcher, useUnmergedTree = true)
        return List(found.fetchSemanticsNodes().size) { found[it] }
    }

    /** Все тексты карточки, кроме названия карты и подписи кнопки: у них свои правила переноса. */
    private fun numbers(): List<SemanticsNodeInteraction> = nodes(isNumber)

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
        // `hasVisualOverflow` здесь не годится: результат для семантики считается по всей доступной ширине
        // и у текста короче неё сообщает о переполнении. Поэтому сверяем сами строки с размером узла.
        (0..lastLine).forEach { line ->
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("$context: '$text' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        }
        val bottom = layout.getLineBottom(lastLine)
        assertTrue("$context: '$text' is $bottom px high in ${layout.size.height}", bottom <= layout.size.height)
    }

    /** Перенос допустим только по пробелу: слово подписи не рвётся посреди. */
    private fun assertBrokenOnlyAtSpaces(layout: TextLayoutResult, context: String) {
        val text = layout.layoutInput.text.text
        val lines = (0 until layout.lineCount).map { text.substring(layout.getLineStart(it), layout.getLineEnd(it)) }
        assertTrue("$context: word broken, $lines", lines.dropLast(1).all { it.endsWith(" ") })
        assertTrue("$context: more than two lines, $lines", lines.size <= 2)
    }

    private fun DpRect.overlaps(other: DpRect): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom

    /** Тексты не наезжают друг на друга и не выходят за края карточки. */
    private fun assertNoOverlap(nodes: List<SemanticsNodeInteraction>) {
        val placed = nodes.map { it.textLayout().layoutInput.text.text to it.getUnclippedBoundsInRoot() }
        placed.forEachIndexed { index, (text, rect) ->
            assertTrue("$text leaves the card: $rect", rect.left >= 0.dp && rect.right <= rowWidth)
            placed.drop(index + 1).forEach { (otherText, other) ->
                assertFalse("$text $rect overlaps $otherText $other", rect.overlaps(other))
            }
        }
    }

    private fun assertCardIsSound(context: String) {
        val numbers = numbers()
        assertEquals(context, TEXTS_ON_CARD, numbers.size)
        numbers.forEach { assertWhole(it.textLayout(), context) }
        val label = labelNode()
        assertWhole(label.textLayout(), context)
        assertBrokenOnlyAtSpaces(label.textLayout(), context)
        assertNoOverlap(numbers + label)
    }

    /** Самые широкие цифры: «100.00%», «888.88pp», трёхзначные ошибки. */
    private fun showWidest(width: Dp) = show(
        width,
        scoreA = first.withMistakes(999).copy(accuracy = 1.0, pp = 888.88),
        scoreB = second.withMistakes(111).copy(accuracy = 0.1112, pp = 100.0),
    )

    /** Во всех формах: числа в одну строку, подпись кнопки целая, ничего не наезжает. */
    private fun assertSingleLinesInEveryShape() {
        AllShapes.forEachIndexed { index, shapes ->
            buttonShapes = shapes
            composeRule.waitForIdle()

            val context = "shapes #$index, $rowWidth, font $fontScale"
            numbers().forEach { node ->
                val layout = node.textLayout()
                assertEquals("$context: '${layout.layoutInput.text.text}' wraps", 1, layout.lineCount)
            }
            assertCardIsSound(context)
        }
    }

    // Плотность как у телефонов: на mdpi ширины строк округляются грубее, чем на экране.
    @Test
    @Config(qualifiers = "w800dp-h800dp-xxhdpi")
    fun `nothing wraps on a 379 dp screen`() {
        fontScale = 1f
        showWidest(SCREEN_379_CARD)

        composeRule.onNodeWithText("888.88pp", useUnmergedTree = true).assertExists()
        assertSingleLinesInEveryShape()
    }

    @Test
    @Config(qualifiers = "w800dp-h800dp-xxhdpi")
    fun `nothing wraps on a 360 dp screen at large font`() {
        showWidest(PHONE)

        assertSingleLinesInEveryShape()
    }

    @Test
    fun `numbers and the button stay whole at large fonts`() {
        assertWholeAtLargeFonts()
    }

    /** При крупном шрифте перенос допустим, но ни одно число не обрезается, а слова подписи не рвутся. */
    private fun assertWholeAtLargeFonts() {
        show(
            PHONE,
            scoreA = first.withMistakes(123).copy(pp = 888.88, accuracy = 1.0),
            scoreB = second.withMistakes(125).copy(pp = 100.0),
        )

        listOf(1.3f, 1.5f, 2f).forEach { scale ->
            fontScale = scale
            AllShapes.forEachIndexed { index, shapes ->
                buttonShapes = shapes
                composeRule.waitForIdle()

                assertCardIsSound("shapes #$index, at $scale")
            }
        }
    }

    @Test
    fun `mistake rows are level when one side has no pp`() {
        show(PHONE, scoreB = second.copy(pp = 0.0))

        assertLevel(listOf("2 misses", "18 misses"))
        assertTrue(bounds("2 misses").top >= bounds("398.71pp").bottom)
    }

    @Test
    fun `stars move to their own line on a 320 dp screen at font scale 2`() {
        fontScale = 2f
        stars = 10.2
        // Капсула сужает содержимое карточки: рядом с обложкой значку не хватает ширины.
        show(SCREEN_320_CARD, shapes = PillShapes)

        val layout = composeRule.onNodeWithText("Expert+ · 10.20★", useUnmergedTree = true).textLayout()
        assertEquals("Expert+\n10.20★", layout.layoutInput.text.text)
        assertWhole(layout, "badge")
    }

    private companion object {
        const val MAP_NAME = "Song"
        const val FONT_SCALE = 1.3f
        const val LEVEL_TOLERANCE = 1f

        /** Значок и два столбца по три значения. */
        const val TEXTS_ON_CARD = 7

        /** Дальше этого от края карточки цифры не стоят (у капсулы отступ содержимого 16 dp). */
        const val MAX_EDGE_INSET = 17f
        val WIDE = 600.dp
        val BUTTON_LABELS = listOf("Compare stats", "Сравнить")

        /** Ширина карточки на телефоне 360 dp с отступами списка. */
        val PHONE = 328.dp

        /** Ширина карточки на экране 320 dp с отступами списка. */
        val SCREEN_320_CARD = 288.dp

        /** Ширина карточки на экране 379 dp с отступами списка. */
        val SCREEN_379_CARD = 347.dp

        /** Ряды цифр: игрок A, игрок B. */
        val ROWS = listOf(
            listOf("92.28%", "82.59%"),
            listOf("398.71pp", "310.75pp"),
            listOf("2 misses", "18 misses"),
        )
    }
}
