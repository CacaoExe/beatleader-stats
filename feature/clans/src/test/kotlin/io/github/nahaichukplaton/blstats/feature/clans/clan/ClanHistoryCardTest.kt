package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClanHistoryCardTest {
    // v2, а не v1: в v1 эффекты выполняются сразу, и Vico может потерять подписку на данные.
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private fun show(
        mode: ClanHistoryMode,
        fontScale: Float = 1f,
        onModeSelected: (ClanHistoryMode) -> Unit = {},
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme {
                    ClanHistoryCard(
                        points = SampleClans.history.chartPoints(),
                        mode = mode,
                        onModeSelected = onModeSelected,
                    )
                }
            }
        }
    }

    @Test
    fun `captured chart names its values and draws`() {
        show(ClanHistoryMode.Captured)

        composeRule.onNodeWithText("Captured").assertIsSelected()
        composeRule.onNodeWithTag(ClanHistoryChartTag)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Captured maps, from 319 to 321")
        // Vico падает при отрисовке, а не в композиции, поэтому кадр нужно нарисовать.
        composeRule.onRoot().captureToImage()
    }

    @Test
    fun `pp chart names its values`() {
        show(ClanHistoryMode.Pp)

        composeRule.onNodeWithText("PP").assertIsSelected()
        composeRule.onNodeWithTag(ClanHistoryChartTag)
            .assertContentDescriptionEquals("Clan PP, from 120,000 to 123,000")
    }

    @Test
    fun `switch reports the chosen mode`() {
        val modes = mutableListOf<ClanHistoryMode>()
        show(ClanHistoryMode.Captured, onModeSelected = modes::add)

        composeRule.onNodeWithText("PP").performClick()

        assertEquals(listOf(ClanHistoryMode.Pp), modes)
    }

    @Test
    fun `at font scale 2 the title and the switch do not overlap`() {
        show(ClanHistoryMode.Captured, fontScale = 2f)

        val title = composeRule.onNodeWithText("History").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val switch = composeRule.onNodeWithText("Captured").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("$title vs $switch", !title.overlaps(switch))
        val chart = composeRule.onNodeWithTag(ClanHistoryChartTag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("$switch vs $chart", switch.bottom <= chart.top)
    }
}
