package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

// Тесты меряют ширину и выравнивание текста: без нативной графики Robolectric меряет текст фиктивно.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w379dp-h900dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompareStatsSheetLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var fontScale by mutableStateOf(1f)
    private var shapes by mutableStateOf<BlStatsShapes>(SkewedShapes)

    private val scoreA = SampleData.scores[1].copy(
        accuracy = 0.9228,
        pp = 398.71,
        rank = 755,
        modifiedScore = 703_928,
        postedAt = Instant.parse("2026-11-27T12:00:00Z"),
    )
    private val scoreB = SampleData.scores[3].copy(
        accuracy = 0.8259,
        pp = 310.75,
        rank = 1_090,
        modifiedScore = 651_002,
        postedAt = Instant.parse("2026-11-12T12:00:00Z"),
    )

    private fun show(
        nameA: String = "Alice",
        nameB: String = "Bob",
        mapName: String = "Song",
        coverUrl: String? = "https://example.com/cover.jpg",
        width: Dp = SCREEN,
    ) {
        val map = MapComparison(
            map = scoreA.map.copy(name = mapName, coverUrl = coverUrl),
            difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = 9.56, ranked = true),
            scoreA = scoreA,
            scoreB = scoreB,
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    Box(Modifier.width(width)) {
                        CompareStatsContent(map = map, nameA = nameA, nameB = nameB)
                    }
                }
            }
        }
    }

    private fun node(text: String): SemanticsNodeInteraction =
        composeRule.onNodeWithText(text, useUnmergedTree = true)

    private fun layout(node: SemanticsNodeInteraction): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    /** Середина самих символов первой строки, а не узла: узел занимает весь столбец при любом выравнивании. */
    private fun glyphCentre(text: String): Float {
        val node = node(text)
        val line = layout(node)
        val left = node.fetchSemanticsNode().boundsInRoot.left
        return (left + (line.getLineLeft(0) + line.getLineRight(0)) / 2) / composeRule.density.density
    }

    private fun assertCentred(value: String, header: String) {
        assertEquals("'$value' under '$header'", glyphCentre(header), glyphCentre(value), CENTRE_TOLERANCE)
    }

    @Test
    fun `values of each player are centred under the player name`() {
        show()

        listOf("92.28%", "398.71pp", "#755", "703,928", "Nov 27, 2026").forEach { assertCentred(it, "Alice") }
        listOf("82.59%", "310.75pp", "#1,090", "651,002", "Nov 12, 2026").forEach { assertCentred(it, "Bob") }
    }

    @Test
    fun `short values are centred too and not pressed to an edge`() {
        show()

        // Короткие «Нет» и «0» показывают, что дело в выравнивании, а не в ширине значения.
        listOf("No").forEach { assertCentred(it, "Bob") }
        listOf("Yes").forEach { assertCentred(it, "Alice") }
    }

    @Test
    fun `centring holds in every shape and at a large font`() {
        fontScale = LARGE_FONT
        show()

        AllShapes.forEach { shape ->
            shapes = shape
            composeRule.waitForIdle()

            listOf("92.28%", "703,928").forEach { assertCentred(it, "Alice") }
            listOf("82.59%", "651,002").forEach { assertCentred(it, "Bob") }
        }
    }

    @Test
    fun `columns of both players have the same width`() {
        show()

        val a = node("Alice").fetchSemanticsNode().boundsInRoot
        val b = node("Bob").fetchSemanticsNode().boundsInRoot
        assertEquals(a.width, b.width, composeRule.density.density)
    }

    @Test
    fun `the longest date and rank fit one line at 379 dp`() {
        show()

        listOf("Nov 27, 2026", "Nov 12, 2026", "#1,090", "703,928", "398.71pp").forEach {
            assertEquals("'$it' wraps", 1, layout(node(it)).lineCount)
        }
    }

    @Test
    fun `nothing is cut at a large font, a wrapped value stays whole`() {
        fontScale = LARGE_FONT
        show()

        listOf("Nov 27, 2026", "#1,090", "398.71pp").forEach { text ->
            val layout = layout(node(text))
            assertEquals("'$text' is cut", text.length, layout.getLineEnd(layout.lineCount - 1))
            assertTrue("'$text' is ellipsized", (0 until layout.lineCount).none(layout::isLineEllipsized))
        }
    }

    @Test
    fun `labels are in the middle column between the two players`() {
        show()

        val labels = listOf("Accuracy", "Rank on map", "Missed notes", "Date")
        val middle = (glyphCentre("Alice") + glyphCentre("Bob")) / 2
        labels.forEach { assertEquals("'$it' is not in the middle", middle, glyphCentre(it), CENTRE_TOLERANCE) }
        val a = node("92.28%").getUnclippedBoundsInRoot()
        val b = node("82.59%").getUnclippedBoundsInRoot()
        val label = node("Accuracy").getUnclippedBoundsInRoot()
        assertTrue("A $a is not left of the label $label", a.right <= label.left)
        assertTrue("B $b is not right of the label $label", b.left >= label.right)
    }

    @Test
    fun `labels fit one line at 379 dp`() {
        show()

        listOf("Accuracy", "Rank on map", "Missed notes", "Max combo", "Full combo", "Modifiers", "Walls hit").forEach {
            assertEquals("'$it' wraps", 1, layout(node(it)).lineCount)
        }
    }

    @Test
    fun `labels are not cut at a large font`() {
        fontScale = LARGE_FONT
        show()

        listOf("Rank on map", "Missed notes", "Full combo").forEach { text ->
            val layout = layout(node(text))
            assertTrue("'$text' is ellipsized", (0 until layout.lineCount).none(layout::isLineEllipsized))
            assertEquals("'$text' is cut", text.length, layout.getLineEnd(layout.lineCount - 1))
        }
    }

    private fun cover() = composeRule.onNodeWithTag(SheetCoverTag, useUnmergedTree = true)

    @Test
    fun `the cover stands left of the map name and is as big as the header`() {
        show()

        val cover = cover().getUnclippedBoundsInRoot()
        val name = node("Song").getUnclippedBoundsInRoot()
        assertTrue("cover $cover is not left of the name $name", cover.right <= name.left)
        assertEquals(COVER_SIZE, cover.width.value, 1f)
        assertEquals(COVER_SIZE, cover.height.value, 1f)
        assertTrue("name $name is not level with the cover $cover", name.top < cover.bottom)
    }

    @Test
    fun `the difficulty badge is under the name, next to the cover`() {
        show()

        val cover = cover().getUnclippedBoundsInRoot()
        val badge = composeRule.onNodeWithContentDescription("Expert+, 9.56 stars").getUnclippedBoundsInRoot()
        assertTrue("badge $badge is not right of the cover $cover", badge.left >= cover.right)
        assertTrue("badge $badge is above the name", badge.top >= node("Song").getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun `the cover is decorative and not clickable`() {
        show()

        cover().assertHasNoClickAction()
        // Название уже написано рядом, TalkBack картинку пропускает.
        composeRule.onNodeWithContentDescription("Cover of Song", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `a map without a cover shows the placeholder in the same place`() {
        show(coverUrl = null)

        val cover = cover().getUnclippedBoundsInRoot()
        assertEquals(COVER_SIZE, cover.width.value, 1f)
        assertTrue(cover.right <= node("Song").getUnclippedBoundsInRoot().left)
    }

    @Test
    @Config(qualifiers = "w328dp-h900dp-xxhdpi")
    fun `a long map name is not cut at 328 dp`() {
        val name = "An Extremely Long Beat Saber Map Name That Goes On And On And Does Not Fit One Line"
        show(mapName = name, width = 328.dp)

        val layout = layout(node(name))
        assertEquals("'$name' is cut", name.length, layout.getLineEnd(layout.lineCount - 1))
        assertTrue("name is ellipsized", (0 until layout.lineCount).none(layout::isLineEllipsized))
        val bounds = node(name).getUnclippedBoundsInRoot()
        assertTrue("name leaves the sheet: $bounds", bounds.right <= 328.dp)
        assertTrue("name runs under the cover", bounds.left >= cover().getUnclippedBoundsInRoot().right)
    }

    @Test
    fun `a long nickname stays centred over its column and is not cut`() {
        show(nameA = "Pilot_exe", nameB = "Opponent")

        val layout = layout(node("Pilot_exe"))
        assertEquals(1, layout.lineCount)
        assertCentred("92.28%", "Pilot_exe")
    }

    private companion object {
        val SCREEN = 379.dp
        const val CENTRE_TOLERANCE = 2f
        const val LARGE_FONT = 1.3f
        const val COVER_SIZE = 64f
    }
}
