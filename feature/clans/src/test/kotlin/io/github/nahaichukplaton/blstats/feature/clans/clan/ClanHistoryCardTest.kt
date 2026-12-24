package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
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

    private var cardWidth = 360.dp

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
                        modifier = Modifier.width(cardWidth).testTag("card"),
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

    private fun boundsOf(text: String) =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Карточка клана на экране 393 dp. Высота — как у карточки, которая ещё не сворачивалась. */
    private fun assertOneRow(shapes: BlStatsShapes) {
        cardWidth = 361.dp
        show(shapes = shapes)

        val (text, captured, pp) = listOf("History", "Captured", "PP").map(::boundsOf)
        val row = title().fetchSemanticsNode().boundsInRoot
        assertEquals("the switch must be in the middle of the row", row.center.y, captured.center.y, 1f)
        assertEquals("the title must be in the middle of the row", row.center.y, text.center.y, 1f)
        assertTrue("$text, $captured, $pp must not overlap", text.right < captured.left && captured.right < pp.left)
        val arrowLeft = row.right - shapes.cardContentInset.value - 16 - 24
        assertTrue("$pp must be left of the arrow at $arrowLeft", pp.right < arrowLeft)
        val axis = composeRule.onNodeWithTag(ClanHistoryAxisTag).fetchSemanticsNode().boundsInRoot
        assertTrue("$axis must be below $row", row.bottom <= axis.top)
        assertEquals(312f, composeRule.onNodeWithTag("card").fetchSemanticsNode().size.height.toFloat(), 2f)
    }

    @Test
    @Config(qualifiers = "w393dp")
    fun `title, switch and arrow share one row and the card is not higher than before`() = assertOneRow(SkewedShapes)

    @Test
    @Config(qualifiers = "w393dp")
    fun `title, switch and arrow share one row in a pill card`() = assertOneRow(PillShapes)

    /** В отличие от `boundsInRoot` узла, не обрезаны краями карточки и экрана. Уменьшение слоем учтено. */
    private fun unclippedBoundsOf(matcher: SemanticsMatcher): Rect {
        val coordinates = composeRule.onNode(matcher).fetchSemanticsNode().layoutInfo.coordinates
        return coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)
    }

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

    /** 320 dp экрана минус отступы страницы по 16 dp. */
    private fun assertWholeOnNarrowScreen(shapes: BlStatsShapes) {
        cardWidth = 288.dp
        show(shapes = shapes, fontScale = 2f)

        listOf("History", "Captured", "PP").forEach(::assertWhole)
        assertTrue("the switch must be below the title", boundsOf("History").bottom <= boundsOf("Captured").top)
        assertTrue("segments must not overlap", boundsOf("Captured").right <= boundsOf("PP").left)
        // Весь переключатель, а не слова: у слов по бокам поля, и вылезший переключатель они бы не показали.
        val switch = unclippedBoundsOf(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        val contentLeft = unclippedBoundsOf(hasTestTag(ClanHistoryAxisTag)).left
        val contentRight = unclippedBoundsOf(hasTestTag("card")).right - shapes.cardContentInset.value - 16
        // Полпикселя — на округление при уменьшении.
        assertTrue("$switch must start at $contentLeft or later", switch.left >= contentLeft - 0.5f)
        assertTrue("$switch must end at $contentRight or earlier", switch.right <= contentRight + 0.5f)
    }

    @Test
    fun `at font scale 2 on a 320dp screen the title and the switch are whole`() =
        assertWholeOnNarrowScreen(SkewedShapes)

    @Test
    fun `at font scale 2 on a 320dp screen the title and the switch are whole in a pill card`() =
        assertWholeOnNarrowScreen(PillShapes)

    @Test
    @Config(qualifiers = "w393dp")
    fun `the row around the switch collapses the card and the switch does not`() {
        val events = mutableListOf<ClanEvent>()
        cardWidth = 361.dp
        show(onEvent = events::add)
        val text = boundsOf("History")
        val captured = boundsOf("Captured")
        val row = title().fetchSemanticsNode().boundsInRoot
        val places = mapOf(
            "title" to text.center,
            "gap" to Offset(text.right + 6f, row.center.y),
            "above the switch" to Offset(captured.center.x, row.top + 3f),
            "arrow" to Offset(row.right - 28f, row.center.y),
        )

        places.forEach { (name, place) ->
            events.clear()
            title().performTouchInput { click(place - row.topLeft) }
            composeRule.waitForIdle()
            assertEquals(name, listOf<ClanEvent>(ClanEvent.HistoryExpandedChanged(false)), events)
        }
        events.clear()
        composeRule.onNodeWithText("Captured").performClick()
        composeRule.waitForIdle()
        assertEquals("the chosen mode does nothing", emptyList<ClanEvent>(), events)
    }

    @Test
    fun `the switch is not a part of the title button`() {
        show()

        val row = title().fetchSemanticsNode()
        assertEquals(listOf("History"), row.config[SemanticsProperties.Text].map { it.text })
        assertFalse("the title is not a group", row.config.contains(SemanticsProperties.SelectableGroup))
        assertTrue("the title must not contain other nodes", row.children.isEmpty())
        val mode = composeRule.onNode(isSelected()).fetchSemanticsNode().config
        assertEquals(listOf("Captured"), mode[SemanticsProperties.Text].map { it.text })
        assertFalse("the segment has no state of the card", mode.contains(SemanticsProperties.StateDescription))
    }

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
