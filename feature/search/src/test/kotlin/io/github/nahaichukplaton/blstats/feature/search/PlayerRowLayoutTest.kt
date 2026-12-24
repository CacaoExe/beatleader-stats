package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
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

    private fun show(player: Player) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.3f)) {
                BlStatsTheme {
                    Box(Modifier.width(360.dp)) {
                        PlayerRow(player = player, onClick = {}, countryRank = true)
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun assertWhole(text: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals("'$text' wraps", 1, layout.lineCount)
        assertFalse("'$text' is ellipsized", layout.isLineEllipsized(0))
        assertFalse("'$text' overflows in height", layout.didOverflowHeight)
        val needed = layout.getLineRight(0) - layout.getLineLeft(0)
        assertTrue("'$text' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        assertTrue("'$text' leaves the screen", node.getUnclippedBoundsInRoot().right <= 360.dp)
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
