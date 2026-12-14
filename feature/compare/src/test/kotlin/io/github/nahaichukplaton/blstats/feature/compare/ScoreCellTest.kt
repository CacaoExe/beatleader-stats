package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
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

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h800dp")
class ScoreCellTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val played = SampleData.scores[1]
    private val missed = played.copy(
        pp = 312.45,
        fullCombo = false,
        missedNotes = 2,
        badCuts = 1,
        bombCuts = 0,
        wallsHit = 0,
    )
    private var positive = Color.Unspecified

    /** A точнее на 9,7 п. п., даёт на 87,96 PP больше и ошибается на 16 раз меньше. */
    private val ahead = missed.copy(accuracy = 0.9228, pp = 398.71, missedNotes = 2, badCuts = 0)
    private val behind = SampleData.scores[3]
        .copy(accuracy = 0.8259, pp = 310.75, missedNotes = 18, badCuts = 0, bombCuts = 0, wallsHit = 0)

    private fun show(scoreB: Score?, scoreA: Score? = played) {
        val map = MapComparison(
            // Название без «pp»: иначе поиск строки PP по подстроке цеплял бы и его.
            map = played.map.copy(name = "Song"),
            difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = 8.4, ranked = true),
            scoreA = scoreA,
            scoreB = scoreB,
        )
        composeRule.setContent {
            BlStatsTheme {
                positive = BlStatsTheme.extendedColors.positive
                MapRow(
                    map = map,
                    nameA = "Alice",
                    nameB = "Bob",
                    highlightOptions = emptyList(),
                    onCompareStats = {},
                    onOpenHighlight = {},
                )
            }
        }
    }

    private fun cell(name: String) = composeRule.onNode(hasContentDescription("$name:", substring = true))

    /** Тексты внутри ячейки видны только в несклеенном дереве: у ячейки своё описание вместо них. */
    private fun cellText(text: String) = composeRule.onNodeWithText(text, useUnmergedTree = true)

    private fun cellTexts(text: String, substring: Boolean = false) =
        composeRule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)

    @Test
    fun `not played cell has no click action`() {
        show(null)

        cell("Bob").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        cell("Bob").assert(hasContentDescription("Bob: not played"))
        cellText("—").assertExists()
    }

    @Test
    fun `played cell shows pp and mistakes`() {
        show(SampleData.scores[3], scoreA = missed)

        cellText("312.45pp").assertExists()
        cellText("3 misses").assertExists()
    }

    @Test
    fun `full combo shows FC instead of mistakes`() {
        show(SampleData.scores[4], scoreA = played)

        cellTexts("FC").assertCountEquals(2)
        cellTexts("miss", substring = true).assertCountEquals(0)
    }

    @Test
    fun `spoken description includes pp and mistakes`() {
        show(SampleData.scores[4], scoreA = missed)

        cell("Alice").assert(hasContentDescription("312.45pp, 3 misses", substring = true))
        cell("Bob").assert(hasContentDescription("Full combo", substring = true))
    }

    /** Ячейки с разным числом ошибок в одной композиции; игрок ячейки назван по этому числу. */
    private fun showCells(vararg mistakes: Int) {
        composeRule.setContent {
            BlStatsTheme {
                Column {
                    mistakes.forEach { count ->
                        ScoreCell(
                            score = missed.copy(missedNotes = count, badCuts = 0),
                            playerName = "P$count",
                            isWinner = false,
                            showPpLine = false,
                            side = ComparisonSide.A,
                        )
                    }
                }
            }
        }
    }

    /** И на экране, и в конце фразы для TalkBack — ровно эта строка. */
    private fun assertMistakesRead(count: Int, expected: String) {
        cellText(expected).assertExists()
        cell("P$count").assert(
            SemanticsMatcher("description ends with '$expected'") { node ->
                node.config[SemanticsProperties.ContentDescription].single().endsWith(", $expected")
            },
        )
    }

    // Строки английские, а формы множественного числа Android выбирает по языку системы.
    @Test
    @Config(qualifiers = "uk-rUA-w800dp-h800dp")
    fun `english misses ignore the plural rules of a Ukrainian system`() {
        showCells(0, 1, 2, 11, 21, 101)

        assertMistakesRead(1, "1 miss")
        listOf(0, 2, 11, 21, 101).forEach { assertMistakesRead(it, "$it misses") }
    }

    @Test
    @Config(qualifiers = "ja-rJP-w800dp-h800dp")
    fun `one miss is singular where the system language has no singular form`() {
        showCells(1, 2)

        assertMistakesRead(1, "1 miss")
        assertMistakesRead(2, "2 misses")
    }

    @Test
    fun `unranked map has no pp in any column`() {
        show(behind.copy(pp = 0.0), scoreA = ahead.copy(pp = 0.0))

        cellTexts("pp", substring = true).assertCountEquals(0)
        cellText("2 misses").assertExists()
        cell("Alice").assert(!hasContentDescription("pp", substring = true))
    }

    @Test
    fun `pp on one side only shows a single pp line`() {
        show(behind.copy(pp = 0.0), scoreA = ahead)

        // Единственная строка с «pp» — у стороны, где PP есть.
        cellTexts("pp", substring = true).assertCountEquals(1)
        cellText("398.71pp").assertExists()
    }

    @Test
    fun `not played first side has a dash`() {
        show(behind, scoreA = null)

        cellText("—").assertExists()
        cell("Alice").assert(hasContentDescription("Alice: not played"))
        cell("Alice").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun `winner percent stays bold and the loser one normal`() {
        show(behind, scoreA = ahead)

        assertEquals(FontWeight.Bold, fontWeight("92.28%"))
        assertEquals(FontWeight.Normal, fontWeight("82.59%"))
    }

    private fun fontWeight(text: String): FontWeight? {
        val layouts = mutableListOf<TextLayoutResult>()
        cellText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.fontWeight
    }

    @Test
    fun `winner percent and full combo are positive and the loser percent is not`() {
        show(behind, scoreA = ahead.copy(fullCombo = true, missedNotes = 0))

        assertEquals(positive, textColor("92.28%"))
        assertEquals(positive, textColor("FC"))
        assertNotEquals(positive, textColor("82.59%"))
    }

    private fun textColor(text: String): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        cellText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color
    }
}
