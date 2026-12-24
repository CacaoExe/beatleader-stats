package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h800dp")
class CompareStatsSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var positive = Color.Unspecified

    /** A лучше по точности, PP, месту, очкам, комбо и FC; B лучше по ошибкам; бомбы, стены и модификаторы равны. */
    private val scoreA = SampleData.scores[1].copy(
        id = 11,
        accuracy = 0.9228,
        pp = 398.71,
        rank = 755,
        modifiedScore = 703_928,
        maxCombo = 667,
        missedNotes = 1,
        badCuts = 2,
        bombCuts = 0,
        wallsHit = 0,
        pauses = 7,
        fullCombo = true,
        modifiers = listOf("PM"),
        postedAt = Instant.parse("2026-11-28T12:00:00Z"),
    )
    private val scoreB = SampleData.scores[3].copy(
        id = 22,
        accuracy = 0.8259,
        pp = 310.75,
        rank = 1_167,
        modifiedScore = 651_002,
        maxCombo = 312,
        missedNotes = 8,
        badCuts = 10,
        bombCuts = 0,
        wallsHit = 0,
        pauses = 6,
        fullCombo = false,
        modifiers = listOf("PM"),
        postedAt = Instant.parse("2026-11-12T12:00:00Z"),
    )

    private fun show(a: Score? = scoreA, b: Score? = scoreB) {
        val any = checkNotNull(a ?: b)
        val map = MapComparison(
            map = any.map.copy(name = "Song"),
            difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = 9.56, ranked = true),
            scoreA = a,
            scoreB = b,
        )
        composeRule.setContent {
            BlStatsTheme {
                positive = BlStatsTheme.extendedColors.positive
                CompareStatsContent(map = map, nameA = "Alice", nameB = "Bob")
            }
        }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value, useUnmergedTree = true)

    private fun texts(value: String) = composeRule.onAllNodesWithText(value, useUnmergedTree = true)

    private fun layout(node: SemanticsNodeInteraction): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun colorOf(value: String): Color = layout(text(value)).layoutInput.style.color

    private fun weightOf(value: String): FontWeight? = layout(text(value)).layoutInput.style.fontWeight

    @Test
    fun `shows the map, the players and every row label`() {
        show()

        listOf("Song", "Alice", "Bob").forEach { text(it).assertExists() }
        listOf(
            "Accuracy", "PP", "Rank on map", "Score", "Max combo", "Missed notes", "Bad cuts", "Bombs hit",
            "Walls hit", "Pauses", "Full combo", "Modifiers", "Date",
        ).forEach { text(it).assertExists() }
    }

    @Test
    fun `shows the values of both players`() {
        show()

        listOf(
            "92.28%", "82.59%", "398.71pp", "310.75pp", "#755", "#1,167", "703,928", "651,002", "667", "312",
            "Yes", "No", "Nov 28, 2026", "Nov 12, 2026",
        ).forEach { text(it).assertExists() }
        // Модификаторы одинаковые у обоих.
        texts("PM").assertCountEquals(2)
    }

    @Test
    fun `an unknown rank on the map is a dash and is not highlighted`() {
        show(a = scoreA.copy(rank = 0))

        texts("#0").assertCountEquals(0)
        assertNotEquals(positive, colorOf("—"))
        assertEquals(positive, colorOf("#1,167"))
    }

    @Test
    fun `better value is green and bold in each row, the other is not`() {
        show()

        listOf("92.28%", "398.71pp", "#755", "703,928", "667", "Yes", "1", "2", "6").forEach { better ->
            assertEquals(better, positive, colorOf(better))
            assertEquals(better, FontWeight.Bold, weightOf(better))
        }
        listOf("82.59%", "310.75pp", "#1,167", "651,002", "312", "No", "8", "10", "7").forEach { worse ->
            assertNotEquals(worse, positive, colorOf(worse))
            assertNotEquals(worse, FontWeight.Bold, weightOf(worse))
        }
    }

    @Test
    fun `equal values highlight nobody`() {
        show()

        // Бомбы и стены: по нулю у каждого игрока.
        texts("0").assertCountEquals(4)
        val zeros = texts("0").fetchSemanticsNodes().size
        repeat(zeros) { index -> assertNotEquals(positive, layout(texts("0")[index]).layoutInput.style.color) }
        texts("PM").fetchSemanticsNodes().indices.forEach { index ->
            assertNotEquals(positive, layout(texts("PM")[index]).layoutInput.style.color)
        }
    }

    @Test
    fun `dates and modifiers are never highlighted`() {
        show(b = scoreB.copy(modifiers = emptyList()))

        listOf("Nov 28, 2026", "Nov 12, 2026", "PM").forEach { assertNotEquals(it, positive, colorOf(it)) }
    }

    @Test
    fun `a side that did not play has dashes in every row`() {
        show(b = null)

        texts("—").assertCountEquals(13)
        // Нечего сравнивать — никто не подсвечен.
        listOf("92.28%", "398.71pp", "#755").forEach { assertNotEquals(it, positive, colorOf(it)) }
    }

    @Test
    fun `unranked map has no pp row`() {
        show(a = scoreA.copy(pp = 0.0), b = scoreB.copy(pp = 0.0))

        composeRule.onNodeWithText("PP", useUnmergedTree = true).assertDoesNotExist()
        texts("—").assertCountEquals(0)
        text("Accuracy").assertExists()
    }

    @Test
    fun `pp on one side only shows a dash on the other side`() {
        show(b = scoreB.copy(pp = 0.0))

        text("PP").assertExists()
        text("398.71pp").assertExists()
        texts("—").assertCountEquals(1)
        assertNotEquals(positive, colorOf("398.71pp"))
    }

    @Test
    fun `no modifiers are shown as a dash`() {
        show(a = scoreA.copy(modifiers = emptyList()), b = scoreB.copy(modifiers = emptyList()))

        texts("—").assertCountEquals(2)
    }

    @Test
    fun `several modifiers are listed with commas`() {
        show(a = scoreA.copy(modifiers = listOf("PM", "NF")))

        text("PM, NF").assertExists()
    }

    @Test
    fun `the sheet has no buttons`() {
        show()

        composeRule.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(0)
        texts("Open Alice’s score").assertCountEquals(0)
        texts("Open Bob’s score").assertCountEquals(0)
    }

    @Test
    fun `each row reads out which value belongs to which player`() {
        show()

        composeRule.onNode(hasContentDescription("Accuracy: Alice 92.28%, Bob 82.59%")).assertExists()
    }

    @Test
    fun `content scrolls when it does not fit`() {
        show()

        composeRule.onNode(hasScrollAction()).assertExists()
    }
}
