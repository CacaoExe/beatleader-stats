package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.search.PlayerTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Ширина текста меряется только в NATIVE: в LEGACY Robolectric меряет текст фиктивно. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp")
class RankingRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val player = Player(
        id = "1",
        name = "Pilot_exe",
        avatarUrl = null,
        country = "RU",
        pp = 12_345.67,
        rank = 1_234,
        countryRank = 12,
        clans = listOf(Clan(1, "BEAT", "#ff8800"), Clan(2, "KAWAII", "#3388ff")),
    )

    /** Строка в списке на экране шириной [screen]: минус поля списка по 16 dp. */
    private fun show(
        screen: Dp,
        place: Int = 123,
        isOwner: Boolean = true,
        shown: Player = player,
        fontScale: Float = 1f,
    ) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                BlStatsTheme {
                    Box(Modifier.width(screen - 32.dp)) {
                        RankingRow(player = shown, place = place, isOwner = isOwner, onClick = {})
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun nameLayout(): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(player.name, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    private fun assertNameWhole() {
        val layout = nameLayout()
        val text = layout.layoutInput.text.text
        assertEquals("'$text' is cut", text.length, layout.getLineEnd(layout.lineCount - 1))
        assertFalse("'$text' is ellipsized", layout.isLineEllipsized(layout.lineCount - 1))
        val needed = layout.getLineRight(0) - layout.getLineLeft(0)
        assertTrue("'$text' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
    }

    @Test
    fun `a nickname with two clan tags is not cut on a 360dp screen`() {
        show(360.dp)

        assertNameWhole()
    }

    @Test
    fun `a nickname with two clan tags is not cut on a 400dp screen`() {
        show(400.dp)

        assertNameWhole()
    }

    private fun placeIsCut(place: Int, fontScale: Float): Boolean {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                BlStatsTheme {
                    Box(Modifier.width(360.dp - 32.dp)) {
                        RankingRow(player = player, place = place, isOwner = false, onClick = {})
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(place.toString(), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        // hasVisualOverflow тут не годится: при softWrap = false абзац всегда растянут на всю ширину.
        val needed = layout.getLineRight(0) - layout.getLineLeft(0)
        return needed > layout.size.width
    }

    @Test
    fun `place numbers are not cut at the normal font scale`() {
        assertFalse(placeIsCut(place = 50, fontScale = 1f))
    }

    @Test
    fun `three digit place is not cut at the normal font scale`() {
        assertFalse(placeIsCut(place = 123, fontScale = 1f))
    }

    @Test
    fun `two digit place is not cut at the double font scale`() {
        assertFalse(placeIsCut(place = 50, fontScale = 2f))
    }

    @Test
    fun `three digit place is not cut at the double font scale`() {
        assertFalse(placeIsCut(place = 123, fontScale = 2f))
    }

    @Test
    fun `the avatar sits close to the left edge`() {
        show(360.dp, place = 5, shown = player.copy(country = "", clans = emptyList()))

        // Ник начинается после аватара 56 dp, зазора 8 dp и отступа текста 4 dp.
        val nameLeft = composeRule.onNodeWithText(player.name, useUnmergedTree = true).getBoundsInRoot().left
        val avatarLeft = nameLeft - 56.dp - 12.dp
        assertTrue("avatar starts at $avatarLeft", avatarLeft <= 8.dp + 22.dp + 12.dp)
    }

    @Test
    fun `clan tags in the ranking row are smaller than the default ones`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                Column {
                    RankingRow(player = player, place = 1, isOwner = false, onClick = {})
                    PlayerTitle(player)
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        val tags = composeRule.onAllNodesWithText("KAWAII", useUnmergedTree = true)
        val compact = tags[0].getBoundsInRoot()
        val regular = tags[1].getBoundsInRoot()
        assertTrue("${compact.height} vs ${regular.height}", compact.height <= regular.height)
        assertTrue("${compact.width} vs ${regular.width}", compact.width < regular.width)
    }

    /** Строки, которыми показана подпись [text]; ни одна не шире своего места. */
    private fun shownLines(text: String): List<String> {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        return List(layout.lineCount) { line ->
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("line $line needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
            layout.layoutInput.text.text.substring(layout.getLineStart(line), layout.getLineEnd(line)).trim()
        }
    }

    @Test
    fun `pp stays visible on a 393dp screen at the double font scale`() {
        show(393.dp, place = 5, fontScale = 2f)

        assertEquals(listOf("#1,234", "12,345.67pp"), shownLines("#1,234 · 12,345.67pp"))
    }

    @Test
    fun `rank and pp keep one line on a 393dp screen at the normal font scale`() {
        show(393.dp)

        assertEquals(listOf("#1,234 · 12,345.67pp"), shownLines("#1,234 · 12,345.67pp"))
    }

    @Test
    fun `a player without a rank gets a dash`() {
        show(393.dp, shown = player.copy(rank = 0))

        assertEquals(listOf("#— · 12,345.67pp"), shownLines("#— · 12,345.67pp"))
    }
}
