package io.github.nahaichukplaton.blstats.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class HomeTileLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun tile(title: String, wide: Boolean = false, subtitle: String? = null) =
        HomeTileItem(title, R.drawable.ic_home_leaderboard, subtitle, {}, wide)

    private fun titles(rows: List<List<HomeTileItem>>) = rows.map { row -> row.map { it.title } }

    @Test
    fun `wide tile takes a whole row`() {
        val rows = tileRowsOf(listOf(tile("A"), tile("B"), tile("C", wide = true)), columns = 2)
        assertEquals(listOf(listOf("A", "B"), listOf("C")), titles(rows))
    }

    @Test
    fun `squares fill rows by column count`() {
        val rows = tileRowsOf(listOf(tile("A"), tile("B"), tile("C"), tile("D"), tile("E")), columns = 2)
        assertEquals(listOf(listOf("A", "B"), listOf("C", "D"), listOf("E")), titles(rows))
    }

    @Test
    fun `wide tile after one square leaves that row incomplete`() {
        val rows = tileRowsOf(listOf(tile("A"), tile("B", wide = true), tile("C")), columns = 2)
        assertEquals(listOf(listOf("A"), listOf("B"), listOf("C")), titles(rows))
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun wideTileIsLowerThanPairedTiles() {
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.fillMaxSize()) {
                    HomeTileGrid(listOf(tile("A"), tile("B"), tile("Wide", wide = true, subtitle = "x vs y")))
                }
            }
        }
        val wide = composeRule.onNodeWithText("Wide").getBoundsInRoot()
        val pair = composeRule.onNodeWithText("A").getBoundsInRoot()
        assertTrue((wide.right - wide.left).value > 0f)
        assertTrue("wide tile not lower than a paired one", (wide.bottom - wide.top) < (pair.bottom - pair.top))
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun contentIsNotClippedAtFontScale2() {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                BlStatsTheme {
                    Box(Modifier.fillMaxSize()) {
                        HomeTileGrid(
                            listOf(
                                tile("Leaderboard"),
                                tile("Clans"),
                                tile("Compare", wide = true, subtitle = "Alice vs Bob"),
                            ),
                        )
                    }
                }
            }
        }
        listOf("Compare", "Alice vs Bob", "Leaderboard", "Clans").forEach { text ->
            val label = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val tile = composeRule.onNode(hasClickAction() and hasText(text)).fetchSemanticsNode().boundsInRoot
            val layouts = mutableListOf<TextLayoutResult>()
            val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            // Узел зажат высотой плитки: если текст в неё не влез, узел ниже, чем нужно самому тексту.
            val needed = layouts.first().multiParagraph.height
            val message = "'$text' is cut by the tile height: ${node.size.height} < $needed"
            assertTrue(message, node.size.height >= needed.toInt())
            val inside = label.top >= tile.top && label.bottom <= tile.bottom
            assertTrue("'$text' sticks out of its tile: $label vs $tile", inside)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun pairedTilesShareTheTallestHeightAtFontScale2() {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                BlStatsTheme {
                    Box(Modifier.fillMaxSize()) {
                        HomeTileGrid(
                            listOf(
                                tile("Short", subtitle = "a"),
                                tile("A much longer tile title here", subtitle = "b"),
                            ),
                        )
                    }
                }
            }
        }
        val a = composeRule.onNode(hasClickAction() and hasText("Short")).getBoundsInRoot()
        val b = composeRule.onNode(hasClickAction() and hasText("A much longer", substring = true)).getBoundsInRoot()
        // Длинная плитка выросла выше минимальной высоты, иначе обе стояли бы на минимуме и тест ничего не ловил.
        assertTrue("long tile did not outgrow the minimum height", (b.bottom - b.top).value > 150f)
        assertEquals(a.bottom - a.top, b.bottom - b.top)
    }
}
