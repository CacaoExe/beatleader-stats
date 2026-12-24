package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HistoryCardTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val fullHistory = SampleData.rankHistory(SampleData.alice.id).sortedBy { it.timestamp }
    private val events = mutableListOf<ProfileEvent>()
    private var expanded by mutableStateOf(false)

    private fun show(
        expanded: Boolean,
        history: List<RankHistoryPoint> = fullHistory,
        widthDp: Int = 360,
        fontScale: Float = 1f,
        shapes: BlStatsShapes = SkewedShapes,
    ) {
        this.expanded = expanded
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    Box(Modifier.width(widthDp.dp)) {
                        HistoryCard(
                            modifier = Modifier.testTag("card"),
                            history = history,
                            mode = ChartMode.Rank,
                            expanded = this@HistoryCardTest.expanded,
                            locale = Locale.US,
                            onEvent = { event ->
                                events += event
                                if (event is ProfileEvent.HistoryExpandedChanged) {
                                    this@HistoryCardTest.expanded = event.expanded
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    private fun title() = composeRule.onNodeWithText("History")

    @Test
    fun `collapsed card is one row without the chart and the switch`() {
        show(expanded = false)

        title().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Rank").assertDoesNotExist()
        composeRule.onNodeWithText("PP").assertDoesNotExist()
    }

    @Test
    fun `the whole row expands and collapses the card`() {
        show(expanded = false)
        title().assertWidthIsEqualTo(360.dp)

        // Мимо надписи и стрелки: по середине строки.
        title().performTouchInput { click(center) }
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertIsDisplayed()
        title().performTouchInput { click(centerRight - Offset(1f, 0f)) }
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertDoesNotExist()

        assertEquals(
            listOf<ProfileEvent>(
                ProfileEvent.HistoryExpandedChanged(true),
                ProfileEvent.HistoryExpandedChanged(false),
            ),
            events,
        )
    }

    /** У капсулы карточка отодвигает содержимое от краёв, но нажиматься строка должна и там. */
    @Test
    fun `the row takes the whole width of a pill card and its title is in line with the content`() {
        show(expanded = true, history = emptyList(), shapes = PillShapes)

        title().assertWidthIsEqualTo(360.dp)
        assertEquals(boundsOf("Not enough data for a chart yet").left, boundsOf("History").left, 0f)
        title().performTouchInput { click(centerLeft + Offset(2f, 0f)) }
        assertEquals(listOf<ProfileEvent>(ProfileEvent.HistoryExpandedChanged(false)), events)
    }

    /** Карточка профиля на экране 393 dp. Высота — как у карточки, которая ещё не сворачивалась. */
    private fun assertOneRow(shapes: BlStatsShapes) {
        show(expanded = false, widthDp = 361, shapes = shapes)
        val collapsed = boundsOf("History")
        title().performClick()

        val (text, rank, pp) = listOf("History", "Rank", "PP").map(::boundsOf)
        val row = title().fetchSemanticsNode().boundsInRoot
        assertEquals("the switch must be in the middle of the row", row.center.y, rank.center.y, 1f)
        assertEquals("the title must be in the middle of the row", row.center.y, text.center.y, 1f)
        assertTrue("$text, $rank, $pp must not overlap", text.right < rank.left && rank.right < pp.left)
        val arrowLeft = row.right - shapes.cardContentInset.value - 12 - 24
        assertTrue("$pp must be left of the arrow at $arrowLeft", pp.right < arrowLeft)
        assertEquals(304f, composeRule.onNodeWithTag("card").fetchSemanticsNode().size.height.toFloat(), 2f)
        assertEquals("the title moves only to the middle of the switch", 12f, text.top - collapsed.top, 1f)
        assertEquals(collapsed.left, text.left, 0f)
    }

    @Test
    @Config(qualifiers = "w393dp")
    fun `title, switch and arrow share one row and the card is not higher than before`() = assertOneRow(SkewedShapes)

    @Test
    @Config(qualifiers = "w393dp")
    fun `title, switch and arrow share one row in a pill card`() = assertOneRow(PillShapes)

    @Test
    @Config(qualifiers = "w393dp")
    fun `the row around the switch collapses the card`() {
        show(expanded = true, widthDp = 361)
        val text = boundsOf("History")
        val rank = boundsOf("Rank")
        val row = title().fetchSemanticsNode().boundsInRoot
        val places = mapOf(
            "title" to text.center,
            "gap" to Offset(text.right + 6f, row.center.y),
            "above the switch" to Offset(rank.center.x, row.top + 3f),
            "arrow" to Offset(row.right - 24f, row.center.y),
        )

        places.forEach { (name, place) ->
            events.clear()
            composeRule.runOnIdle { expanded = true }
            title().performTouchInput { click(place - row.topLeft) }
            composeRule.waitForIdle()
            assertEquals(name, listOf<ProfileEvent>(ProfileEvent.HistoryExpandedChanged(false)), events)
        }
    }

    @Test
    fun `the switch is not a part of the title button`() {
        show(expanded = true)

        val row = title().fetchSemanticsNode()
        assertEquals(listOf("History"), row.config[SemanticsProperties.Text].map { it.text })
        assertFalse("the title is not a group", row.config.contains(SemanticsProperties.SelectableGroup))
        assertTrue("the title must not contain other nodes", row.children.isEmpty())
        val rank = composeRule.onNode(isSelected()).fetchSemanticsNode().config
        assertEquals(listOf("Rank"), rank[SemanticsProperties.Text].map { it.text })
        assertFalse("the segment has no state of the card", rank.contains(SemanticsProperties.StateDescription))
    }

    @Test
    fun `switch and chart do not collapse the card`() {
        show(expanded = true)

        composeRule.onNodeWithText("Rank").performClick()
        composeRule.onNodeWithText("PP").performClick()
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).performTouchInput { click(center) }

        assertEquals(listOf<ProfileEvent>(ProfileEvent.ChartModeSelected(ChartMode.Pp)), events)
    }

    @Test
    fun `too few points show the text only in the expanded card`() {
        show(expanded = false, history = fullHistory.take(1))
        composeRule.onNodeWithText("Not enough data for a chart yet").assertDoesNotExist()

        title().performClick()

        composeRule.onNodeWithText("Not enough data for a chart yet").assertIsDisplayed()
        composeRule.onNodeWithText("Rank").assertIsDisplayed()
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertDoesNotExist()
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

    private fun boundsOf(text: String) =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun assertWhole(text: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        assertEquals("'$text' must take one line", 1, layout.lineCount)
        assertFalse("'$text' must not be ellipsized", layout.isLineEllipsized(0))
        // Подписи переключателя стоят по центру, поэтому сравниваем ширину строки, а не её правый край.
        val needed = layout.getLineRight(0) - layout.getLineLeft(0)
        assertTrue("'$text' needs $needed px, has ${node.size.width}", needed <= node.size.width)
        assertTrue("'$text' must fit its height", layout.getLineBottom(0) <= node.size.height)
    }

    /** 320 dp экрана минус отступы профиля по 16 dp. */
    private fun assertWholeOnNarrowScreen(shapes: BlStatsShapes) {
        show(expanded = true, widthDp = 288, fontScale = 2f, shapes = shapes)

        listOf("History", "Rank", "PP").forEach(::assertWhole)
        assertTrue("the switch must be below the title", boundsOf("History").bottom <= boundsOf("Rank").top)
        assertTrue("segments must not overlap", boundsOf("Rank").right <= boundsOf("PP").left)
        val card = title().fetchSemanticsNode().boundsInRoot
        assertTrue("the switch must stay inside the card", boundsOf("PP").right <= card.right)
        val chart = composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("the chart must be below the switch", boundsOf("Rank").bottom <= chart.top)
    }

    @Test
    fun `at font scale 2 on a 320dp screen the title and the switch are whole`() =
        assertWholeOnNarrowScreen(SkewedShapes)

    @Test
    fun `at font scale 2 on a 320dp screen the title and the switch are whole in a pill card`() =
        assertWholeOnNarrowScreen(PillShapes)
}
