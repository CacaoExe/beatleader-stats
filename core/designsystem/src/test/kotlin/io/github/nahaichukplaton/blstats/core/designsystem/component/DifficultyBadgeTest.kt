package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val OneLine = "Expert+ · 10.20★"

/** Ширина текста меряется только в NATIVE: в LEGACY Robolectric меряет текст фиктивно. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h800dp")
class DifficultyBadgeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var boxWidth by mutableStateOf(600.dp)

    private fun show(width: Dp, fontScale: Float, stars: Double? = 10.2) {
        boxWidth = width
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    Box(Modifier.width(boxWidth)) {
                        DifficultyBadge(MapDifficulty(Difficulty.ExpertPlus, "Standard", stars, ranked = stars != null))
                    }
                }
            }
        }
    }

    private fun badge(text: String = OneLine) = composeRule.onNodeWithText(text)

    /** Строки значка; каждая помещается в нём целиком. */
    private fun lines(text: String = OneLine): List<String> {
        val layouts = mutableListOf<TextLayoutResult>()
        badge(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        return List(layout.lineCount) { line ->
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("line $line needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
            layout.layoutInput.text.text.substring(layout.getLineStart(line), layout.getLineEnd(line)).trim()
        }
    }

    @Test
    fun `stars move to the second line as a whole when the badge does not fit`() {
        show(width = 150.dp, fontScale = 2f)

        assertEquals(listOf("Expert+", "10.20★"), lines())
        badge().assert(hasContentDescription("Expert+, 10.20 stars"))
    }

    @Test
    fun `the badge keeps one line as long as it fits exactly`() {
        show(width = 600.dp, fontScale = 2f)
        assertEquals(listOf(OneLine), lines())
        val wide = badge().getUnclippedBoundsInRoot()

        boxWidth = wide.width
        composeRule.waitForIdle()
        assertEquals(listOf(OneLine), lines())
        assertEquals(wide.width, badge().getUnclippedBoundsInRoot().width)
        assertEquals(wide.height, badge().getUnclippedBoundsInRoot().height)

        boxWidth = wide.width - 2.dp
        composeRule.waitForIdle()
        assertEquals(listOf("Expert+", "10.20★"), lines())
    }

    @Test
    fun `a badge without stars has only the name`() {
        show(width = 150.dp, fontScale = 2f, stars = null)

        assertEquals(listOf("Expert+"), lines("Expert+"))
        badge("Expert+").assert(hasContentDescription("Expert+"))
    }
}
