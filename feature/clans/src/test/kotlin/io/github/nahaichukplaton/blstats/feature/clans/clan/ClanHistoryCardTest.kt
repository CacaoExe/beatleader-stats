package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        mode: ClanHistoryMode = ClanHistoryMode.Captured,
        expanded: Boolean = true,
        fontScale: Float = 1f,
        shapes: BlStatsShapes = SkewedShapes,
        onEvent: (ClanEvent) -> Unit = {},
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    ClanHistoryCard(
                        points = SampleClans.history.chartPoints(),
                        mode = mode,
                        expanded = expanded,
                        onEvent = onEvent,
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
        val events = mutableListOf<ClanEvent>()
        show(ClanHistoryMode.Captured, onEvent = events::add)

        composeRule.onNodeWithText("PP").performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.HistoryModeSelected(ClanHistoryMode.Pp)), events)
    }

    @Test
    fun `at font scale 2 the title, the axis name and the switch do not overlap`() {
        show(ClanHistoryMode.Captured, fontScale = 2f)

        val title = composeRule.onNodeWithText("History").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val axis = composeRule.onNodeWithTag(ClanHistoryAxisTag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val switch = composeRule.onNodeWithText("Captured").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("$title vs $axis", title.bottom <= axis.top)
        assertTrue("$title vs $switch", title.bottom <= switch.top)
        assertTrue("$axis vs $switch", !axis.overlaps(switch))
        val chart = composeRule.onNodeWithTag(ClanHistoryChartTag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("$switch vs $chart", switch.bottom <= chart.top)
    }

    private fun title() = composeRule.onNodeWithText("History")

    @Test
    fun `collapsed card is one row without the chart and the switch`() {
        show(expanded = false)

        title().assertIsDisplayed()
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertDoesNotExist()
        composeRule.onNodeWithText("Captured").assertDoesNotExist()
        composeRule.onNodeWithText("PP").assertDoesNotExist()
        composeRule.onRoot().captureToImage()
    }

    @Test
    fun `the whole row asks to expand and to collapse the card`() {
        val events = mutableListOf<ClanEvent>()
        var expanded by mutableStateOf(false)
        composeRule.setContent {
            BlStatsTheme {
                ClanHistoryCard(
                    points = SampleClans.history.chartPoints(),
                    mode = ClanHistoryMode.Captured,
                    expanded = expanded,
                    onEvent = {
                        events += it
                        expanded = (it as ClanEvent.HistoryExpandedChanged).expanded
                    },
                )
            }
        }
        title().assertWidthIsEqualTo(360.dp).assertHeightIsAtLeast(48.dp)

        // Мимо надписи и стрелки: по середине строки.
        title().performTouchInput { click(center) }
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertIsDisplayed()
        title().performTouchInput { click(centerRight - Offset(1f, 0f)) }
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertDoesNotExist()

        assertEquals(
            listOf<ClanEvent>(ClanEvent.HistoryExpandedChanged(true), ClanEvent.HistoryExpandedChanged(false)),
            events,
        )
    }

    /** У капсулы карточка отодвигает содержимое от краёв, но нажиматься строка должна и там. */
    @Test
    fun `the row takes the whole width of a pill card and its title stays above the axis name`() {
        val events = mutableListOf<ClanEvent>()
        show(shapes = PillShapes, onEvent = events::add)

        title().assertWidthIsEqualTo(360.dp)
        title().performTouchInput { click(centerLeft + Offset(2f, 0f)) }
        assertEquals(listOf<ClanEvent>(ClanEvent.HistoryExpandedChanged(false)), events)
        val text = composeRule.onNodeWithText("History", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val axis = composeRule.onNodeWithTag(ClanHistoryAxisTag).fetchSemanticsNode().boundsInRoot
        assertEquals(axis.left, text.left, 0f)
    }

    private fun assertSpoken(expanded: Boolean, state: String, action: String) {
        show(expanded = expanded)

        val row = title().fetchSemanticsNode().config
        assertTrue("the row must stay a heading", row.contains(SemanticsProperties.Heading))
        assertEquals(Role.Button, row[SemanticsProperties.Role])
        assertEquals(state, row[SemanticsProperties.StateDescription])
        assertEquals(action, row[SemanticsActions.OnClick].label)
        assertFalse("the arrow says nothing", row.contains(SemanticsProperties.ContentDescription))
    }

    @Test
    fun `collapsed row is a heading and a button that shows the chart`() =
        assertSpoken(expanded = false, state = "Collapsed", action = "Show the chart")

    @Test
    fun `expanded row is a heading and a button that hides the chart`() =
        assertSpoken(expanded = true, state = "Expanded", action = "Hide the chart")

    @Test
    fun `the chart area does not collapse the card`() {
        val events = mutableListOf<ClanEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithTag(ClanHistoryChartTag).performTouchInput { click(center) }

        assertEquals(emptyList<ClanEvent>(), events)
    }
}
