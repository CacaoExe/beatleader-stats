package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Мировое место в карточке показателей: 0 — игрок без места, а не лучший. */
@RunWith(RobolectricTestRunner::class)
class StatsCardRankTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun player(id: String, rank: Int, pp: Double) =
        Player(id = id, name = id, avatarUrl = null, country = "UA", pp = pp, rank = rank, countryRank = 1)

    private fun show(rankA: Int, rankB: Int, ppA: Double = 100.0, ppB: Double = 100.0) {
        composeRule.setContent {
            BlStatsTheme { StatsCard(playerA = player("a", rankA, ppA), playerB = player("b", rankB, ppB)) }
        }
    }

    /** Лучшее значение выделено жирным. */
    private fun SemanticsNodeInteraction.isHighlighted(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.fontWeight == FontWeight.Bold
    }

    private fun highlighted(text: String): Boolean = composeRule.onNodeWithText(text).isHighlighted()

    @Test
    fun `a known rank beats an unknown one of the first player`() {
        show(rankA = 0, rankB = 500)

        assertEquals(false, highlighted("#—"))
        assertEquals(true, highlighted("#500"))
    }

    @Test
    fun `a known rank beats an unknown one of the second player`() {
        show(rankA = 500, rankB = 0)

        assertEquals(true, highlighted("#500"))
        assertEquals(false, highlighted("#—"))
    }

    @Test
    fun `two unknown ranks highlight nobody`() {
        show(rankA = 0, rankB = 0)

        val dashes = composeRule.onAllNodesWithText("#—").assertCountEquals(2)
        repeat(2) { assertEquals(false, dashes[it].isHighlighted()) }
    }

    @Test
    fun `the smaller of two known ranks is still better`() {
        show(rankA = 10, rankB = 500)

        assertEquals(true, highlighted("#10"))
        assertEquals(false, highlighted("#500"))
    }

    @Test
    fun `zero pp is a value and not an unknown one`() {
        show(rankA = 0, rankB = 500, ppA = 0.0, ppB = 250.0)

        assertEquals(false, highlighted("0.00"))
        assertEquals(true, highlighted("250.00"))
    }
}
