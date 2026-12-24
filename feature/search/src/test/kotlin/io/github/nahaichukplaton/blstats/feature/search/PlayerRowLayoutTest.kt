package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val RowTag = "player-row"

/** Ширина текста меряется только в NATIVE: в LEGACY Robolectric меряет текст фиктивно. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp")
class PlayerRowLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val player = Player(
        id = "1",
        name = "Pierre",
        avatarUrl = null,
        country = "FR",
        pp = 20_000.0,
        rank = 12_345,
        countryRank = 54_321,
        clans = listOf(Clan(1, "BEAT", "#ff8800")),
    )

    private fun show(player: Player, width: Dp = 360.dp, fontScale: Float = 1.3f, countryRank: Boolean = true) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    Box(Modifier.width(width)) {
                        PlayerRow(
                            player = player,
                            onClick = {},
                            modifier = Modifier.testTag(RowTag),
                            countryRank = countryRank,
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    /** Подпись [text] видна целиком и стоит строками [lines]; TalkBack при этом читает [text]. */
    private fun assertWhole(text: String, lines: List<String> = listOf(text), width: Dp = 360.dp) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        val shown = layout.layoutInput.text.text
        val shownLines = List(layout.lineCount) { line ->
            shown.substring(layout.getLineStart(line), layout.getLineEnd(line)).trim()
        }
        assertEquals(lines, shownLines)
        assertFalse("'$text' overflows in height", layout.didOverflowHeight)
        lines.indices.forEach { line ->
            assertFalse("'${lines[line]}' is ellipsized", layout.isLineEllipsized(line))
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("'${lines[line]}' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        }
        assertTrue("'$text' leaves the screen", node.getUnclippedBoundsInRoot().right <= width)
    }

    private fun assertRowHeight(expected: Dp) {
        val row = composeRule.onNodeWithTag(RowTag).getUnclippedBoundsInRoot()
        assertEquals(expected.value, (row.bottom - row.top).value, 0.5f)
    }

    @Test
    fun `pp moves to its own line on 320dp at font scale 2`() {
        show(player.copy(rank = 334_301, pp = 1_234.56), width = 288.dp, fontScale = 2f, countryRank = false)

        assertWhole("#334,301 · 1,234.56pp", lines = listOf("#334,301", "1,234.56pp"), width = 288.dp)
    }

    @Test
    fun `country row wraps the same way on 320dp at font scale 2`() {
        val last = player.copy(rank = 334_301, countryRank = 108_555, pp = 1_234.56)
        show(last, width = 288.dp, fontScale = 2f)

        assertWhole("#108,555 · 1,234.56pp", lines = listOf("#108,555", "1,234.56pp"), width = 288.dp)
        assertWhole("Global #334,301", lines = listOf("Global", "#334,301"), width = 288.dp)
    }

    @Test
    @Config(qualifiers = "w393dp")
    fun `a row on 393dp keeps one line and its height`() {
        show(player, width = 361.dp, fontScale = 1f, countryRank = false)

        assertWhole("#12,345 · 20,000.00pp", width = 361.dp)
        assertRowHeight(80.dp)
    }

    @Test
    @Config(qualifiers = "w393dp")
    fun `a country row on 393dp keeps one line and its height`() {
        show(player, width = 361.dp, fontScale = 1f)

        assertWhole("#54,321 · 20,000.00pp", width = 361.dp)
        assertWhole("Global #12,345", width = 361.dp)
        assertRowHeight(80.dp)
    }

    @Test
    fun `country row keeps both pieces whole on a 360dp screen at font scale 1_3`() {
        show(player)

        assertWhole("#54,321 · 20,000.00pp")
        assertWhole("Global #12,345")
    }

    @Test
    fun `unknown country rank shows a dash and keeps the global rank`() {
        show(player.copy(countryRank = 0))

        assertWhole("#— · 20,000.00pp")
        assertWhole("Global #12,345")
    }

    @Test
    fun `unknown global rank shows a dash and keeps the country rank`() {
        show(player.copy(rank = 0))

        assertWhole("#54,321 · 20,000.00pp")
        assertWhole("Global #—")
    }
}
