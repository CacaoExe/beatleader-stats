package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

private const val Previous = "Previous page"
private const val Next = "Next page"

/** Несколько кадров: хватает на новую композицию, пока часы стоят. */
private const val ShortWaitMillis = 100L

private fun rankingPlayers(page: Int) = List(50) { i ->
    val rank = (page - 1) * 50 + i + 1
    Player("$rank", "Player $rank", null, "FR", pp = 100.0, rank = rank, countryRank = rank)
}

private fun leaderboard(page: Int = 2, pageCount: Int? = 6_687, topPlayers: TopPlayers? = null) = SearchUiState(
    following = FollowingSuggestions.Hidden,
    topPlayers = topPlayers ?: TopPlayers.Loaded(rankingPlayers(page)),
    myCountry = "FR",
    page = page,
    pageCount = pageCount,
)

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h852dp")
class RankingPagerTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val events = mutableListOf<SearchEvent>()
    private var state by mutableStateOf(leaderboard())
    private var onProfile by mutableStateOf(false)

    private fun show(initial: SearchUiState = leaderboard()) {
        state = initial
        // Блик заглушек бесконечный: пока он на экране, часы стоят.
        if (initial.topPlayers == TopPlayers.Loading) composeRule.mainClock.autoAdvance = false
        composeRule.setContent { Screen() }
        composeRule.mainClock.advanceTimeByFrame()
    }

    @Composable
    private fun Screen() {
        BlStatsTheme { SearchScreen(state = state, onEvent = { events += it }, onPlayerClick = {}) }
    }

    private fun button(description: String) = composeRule.onNodeWithContentDescription(description)

    private fun count(text: String) =
        composeRule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    private fun list() = composeRule.onNode(hasScrollToIndexAction())

    @Test
    fun `the pager names the page and the number of pages and turns them`() {
        show()

        composeRule.onNodeWithText("Page 2 of 6,687").assertIsDisplayed()
        button(Previous).assertIsDisplayed().assertIsEnabled().performClick()
        button(Next).assertIsDisplayed().assertIsEnabled().performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.PageSelected(1), SearchEvent.PageSelected(3)), events)
    }

    @Test
    fun `previous is off on the first page and next on the last one`() {
        show(leaderboard(page = 1))
        button(Previous).assertIsNotEnabled()
        button(Next).assertIsEnabled()

        state = leaderboard(page = 6_687)

        composeRule.onNodeWithText("Page 6,687 of 6,687").assertIsDisplayed()
        button(Previous).assertIsEnabled()
        button(Next).assertIsNotEnabled()
    }

    @Test
    fun `the country ranking has the pager too`() {
        show(leaderboard(pageCount = 172).copy(rankingScope = RankingScope.Country))

        composeRule.onNodeWithText("France ranking").assertIsDisplayed()
        composeRule.onNodeWithText("Page 2 of 172").assertIsDisplayed()
    }

    @Test
    fun `there is no pager for a query, for a single page and before the first answer`() {
        show(leaderboard().copy(query = "a"))
        assertEquals(0, count("Page 2 of"))

        state = leaderboard().copy(query = "a", results = SearchResults.Loaded(rankingPlayers(1)))
        composeRule.waitForIdle()
        assertEquals(0, count("Page 2 of"))

        listOf(1, null).forEach { pageCount ->
            state = leaderboard(page = 1, pageCount = pageCount)
            composeRule.waitForIdle()
            assertEquals(0, count("Page 1 of"))
        }
    }

    @Test
    fun `the pager stays in place while a page loads and when it fails`() {
        show()
        val loaded = composeRule.onNodeWithText("Page 2 of 6,687").getUnclippedBoundsInRoot()

        composeRule.mainClock.autoAdvance = false
        state = leaderboard(topPlayers = TopPlayers.Loading)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(ShortWaitMillis)
        assertEquals(0, count("Player 5"))
        assertEquals(loaded, composeRule.onNodeWithText("Page 2 of 6,687").getUnclippedBoundsInRoot())

        state = leaderboard(topPlayers = TopPlayers.Failed(DataError.Network))
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(ShortWaitMillis)
        assertEquals(loaded, composeRule.onNodeWithText("Page 2 of 6,687").getUnclippedBoundsInRoot())
        button(Previous).assertIsEnabled()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(listOf<SearchEvent>(SearchEvent.RetrySuggestions), events)
    }

    @Test
    fun `a new page starts from the top`() {
        show()
        list().performScrollToIndex(30)
        assertEquals(0, count("Player 51"))

        state = leaderboard(page = 3)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Player 101").assertIsDisplayed()
    }

    @Test
    fun `coming back from a profile keeps the place in the page`() {
        composeRule.setContent {
            val holder = rememberSaveableStateHolder()
            if (!onProfile) holder.SaveableStateProvider("leaderboard") { Screen() }
        }
        list().performScrollToIndex(30)
        composeRule.onNodeWithText("Player 80").assertIsDisplayed()

        onProfile = true
        composeRule.waitForIdle()
        onProfile = false
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Player 80").assertIsDisplayed()
    }
}

/**
 * Размер экрана по умолчанию: при `w393dp-h852dp` любой `AlertDialog` с полем ввода в Robolectric бесконечно
 * перемеряется, и тест падает с `AppNotIdleException`.
 */
@RunWith(RobolectricTestRunner::class)
class GoToPageDialogTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val events = mutableListOf<SearchEvent>()

    @Composable
    private fun Screen() {
        BlStatsTheme { SearchScreen(state = leaderboard(), onEvent = { events += it }, onPlayerClick = {}) }
    }

    /** Поле в диалоге; ещё одно поле, поиск, есть на экране под ним. */
    private fun numberField() = composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))

    private fun count(text: String) =
        composeRule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().size

    @Test
    fun `the label opens the dialog and a valid number opens the page`() {
        composeRule.setContent { Screen() }

        val label = composeRule.onNodeWithText("Page 2 of 6,687").assertHasClickAction()
        assertEquals("Go to page", label.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        label.performClick()
        composeRule.onNodeWithText("From 1 to 6,687").assertIsDisplayed()
        numberField().performTextInput("6,687")
        composeRule.onNodeWithText("Go").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.PageSelected(6_687)), events)
        assertEquals(0, count("Go to page"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a tap on the arrow next to the label opens the dialog`() {
        composeRule.setContent { Screen() }

        val button = composeRule.onNodeWithText("Page 2 of 6,687")
        val arrow = composeRule.onNodeWithTag(PageArrowTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val origin = button.fetchSemanticsNode().boundsInRoot.topLeft
        button.performTouchInput { click(arrow.center - origin) }

        composeRule.onNodeWithText("From 1 to 6,687").assertIsDisplayed()
    }

    /** Каждый неверный номер проверяется в новом окне: ошибка от прошлого не засчитывается. */
    private fun assertRejected(input: String) {
        composeRule.setContent { Screen() }
        composeRule.onNodeWithText("Page 2 of 6,687").performClick()
        if (input.isNotEmpty()) numberField().performTextInput(input)
        assertEquals(0, count("Enter a page number"))

        composeRule.onNodeWithText("Go").performClick()

        composeRule.onNodeWithText("Enter a page number from 1 to 6,687").assertIsDisplayed()
        assertEquals(emptyList<SearchEvent>(), events)
    }

    private fun assertAccepted(input: String, page: Int) {
        composeRule.setContent { Screen() }
        composeRule.onNodeWithText("Page 2 of 6,687").performClick()
        numberField().performTextInput(input)
        composeRule.onNodeWithText("Go").performClick()

        assertEquals(listOf<SearchEvent>(SearchEvent.PageSelected(page)), events)
        assertEquals(0, count("Go to page"))
    }

    @Test
    fun `an empty number is an error`() = assertRejected("")

    @Test
    fun `page zero is an error`() = assertRejected("0")

    @Test
    fun `a page past the last one is an error`() = assertRejected("6688")

    @Test
    fun `a number that is too big is an error`() = assertRejected("99999999999999")

    @Test
    fun `a long number is not cut to another page`() = assertRejected("0000000000120")

    @Test
    fun `a separator out of its place is an error`() = assertRejected("1,5")

    @Test
    fun `the first page is accepted`() = assertAccepted("1", page = 1)

    @Test
    fun `the last page is accepted`() = assertAccepted("6687", page = 6_687)

    @Test
    fun `a corrected number clears the error and the keyboard action opens the page`() {
        composeRule.setContent { Screen() }
        composeRule.onNodeWithText("Page 2 of 6,687").performClick()
        numberField().performTextInput("0")
        composeRule.onNodeWithText("Go").performClick()
        composeRule.onNodeWithText("Enter a page number from 1 to 6,687").assertIsDisplayed()

        numberField().performTextReplacement("12")
        assertEquals(0, count("Enter a page number"))
        numberField().performImeAction()
        assertEquals(listOf<SearchEvent>(SearchEvent.PageSelected(12)), events)
    }

    @Test
    fun `the dialog and the typed number survive a rotation and cancel closes it`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Screen() }
        composeRule.onNodeWithText("Page 2 of 6,687").performClick()
        numberField().performTextInput("77")

        restoration.emulateSavedInstanceStateRestore()

        numberField().assert(hasText("77"))
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(0, count("Go to page"))
        assertTrue(events.isEmpty())
    }

    @Test
    fun `the page number is read with the separator of the locale`() {
        assertEquals(6_687, parsePage("6,687", 6_687, Locale.US))
        assertEquals(6_687, parsePage(" 6.687", 6_687, Locale.GERMANY))
        assertEquals("a plain space works as the narrow one", 6_687, parsePage("6 687", 6_687, Locale.FRANCE))
        assertEquals(1_234_567, parsePage("1,234,567", 2_000_000, Locale.US))
    }

    @Test
    fun `a number that can be read in two ways is not a page`() {
        val separators = listOf("6.687", "1,5", "1.5", "66,87", "6687,", ",687", "0,120", "1234,567")
        val others = listOf("-1", "+1", "1 20", "1            20")
        (separators + others).forEach { assertNull("'$it'", parsePage(it, 6_687_000, Locale.US)) }
    }
}

/** Размеры текста меряются только в NATIVE: в LEGACY Robolectric меряет текст фиктивно. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w900dp-h900dp")
class RankingPagerLayoutTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private fun show(size: DpSize, fontScale: Float, shapes: BlStatsShapes = SkewedShapes, page: Int = 1) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    Box(Modifier.size(size)) {
                        SearchScreen(leaderboard(page), onEvent = {}, onPlayerClick = {})
                    }
                }
            }
        }
    }

    private fun assertPagerFits(size: DpSize, page: Int = 1) {
        val label = "Page %,d of 6,687".format(Locale.US, page)
        listOf("Previous", "Next", label).forEach { text ->
            val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals("'$text' wraps", 1, layout.lineCount)
            assertFalse("'$text' is ellipsized", layout.isLineEllipsized(0))
            val needed = layout.getLineRight(0) - layout.getLineLeft(0)
            assertTrue("'$text' needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
            val bounds = node.getUnclippedBoundsInRoot()
            assertTrue("'$text' leaves the screen: $bounds", bounds.left >= 0.dp && bounds.right <= size.width)
            assertTrue("'$text' leaves the screen: $bounds", bounds.bottom <= size.height)
        }
        val previous = composeRule.onNodeWithContentDescription(Previous).getUnclippedBoundsInRoot()
        val next = composeRule.onNodeWithContentDescription(Next).getUnclippedBoundsInRoot()
        assertTrue("the buttons overlap", previous.right <= next.left)
        val labelText = composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val labelButton = composeRule.onNodeWithText(label).getUnclippedBoundsInRoot()
        val arrow = composeRule.onNodeWithTag(PageArrowTag, useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertEquals("the arrow is squeezed", 18f, (arrow.right - arrow.left).value, 0.5f)
        assertTrue("the arrow is not right after the text", arrow.left >= labelText.right - 0.5.dp)
        assertTrue("the arrow leaves its button", arrow.right <= labelButton.right + 0.5.dp)
        assertTrue("the arrow leaves the screen", labelButton.left >= 0.dp && arrow.right <= size.width)
        val textCenter = (labelText.top + labelText.bottom) / 2
        val arrowCenter = (arrow.top + arrow.bottom) / 2
        assertEquals("the arrow is not level with the text", textCenter.value, arrowCenter.value, 1f)
    }

    @Test
    fun `nothing is clipped on 320dp at font scale 2 with skewed buttons`() {
        val size = DpSize(320.dp, 600.dp)
        show(size, fontScale = 2f)
        assertPagerFits(size)
    }

    @Test
    fun `nothing is clipped on 320dp at font scale 2 with pill buttons`() {
        val size = DpSize(320.dp, 600.dp)
        show(size, fontScale = 2f, shapes = PillShapes, page = 6_687)
        assertPagerFits(size, page = 6_687)
    }

    @Test
    fun `everything stands in one row on a 360dp screen`() {
        val size = DpSize(360.dp, 600.dp)
        show(size, fontScale = 1f, page = 6_687)
        assertPagerFits(size, page = 6_687)

        val label = composeRule.onNodeWithText("Page 6,687 of 6,687").getUnclippedBoundsInRoot()
        val next = composeRule.onNodeWithContentDescription(Next).getUnclippedBoundsInRoot()
        assertTrue(label.top < next.bottom && next.top < label.bottom)
        assertTrue(label.right <= next.left)
    }

    @Test
    fun `touch targets are at least 48dp`() {
        show(DpSize(360.dp, 600.dp), fontScale = 1f)

        listOf(
            composeRule.onNodeWithContentDescription(Previous),
            composeRule.onNodeWithContentDescription(Next),
            composeRule.onNodeWithText("Page 1 of 6,687"),
        ).forEach { node ->
            // Место узла в раскладке: touchBoundsInRoot сам дотягивает до 48 dp и ничего не проверил бы.
            val layout = node.fetchSemanticsNode().layoutInfo
            with(composeRule.density) {
                assertTrue("${layout.width}x${layout.height}", minOf(layout.width, layout.height).toDp() >= 48.dp)
            }
        }
    }

    /** Альбомная ориентация: между верхней и нижней панелью остаётся около 225 dp. */
    @Test
    fun `the list keeps a row of space on a low screen`() {
        val size = DpSize(800.dp, 225.dp)
        show(size, fontScale = 1f)

        assertPagerFits(size)
        val list = composeRule.onNode(hasScrollToIndexAction()).getUnclippedBoundsInRoot()
        assertTrue("the list is $list", list.bottom - list.top >= 80.dp)
        composeRule.onNodeWithText("Global").assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(1)
        composeRule.onNodeWithText("Player 1").assertIsDisplayed()
    }

    @Test
    fun `the switch stays visible on a low screen when the first answer comes`() {
        val loading = leaderboard(page = 1, pageCount = null, topPlayers = TopPlayers.Loading)
        var state by mutableStateOf(loading.copy(myCountry = null, rankingPending = true))
        // Блик заглушек бесконечный: часы двигаем сами.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.size(DpSize(800.dp, 225.dp))) { SearchScreen(state, onEvent = {}, onPlayerClick = {}) }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        listOf(
            loading,
            leaderboard(page = 1),
            loading,
            leaderboard(page = 1, pageCount = null, topPlayers = TopPlayers.Failed(DataError.Network)),
        ).forEach { next ->
            state = next
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeBy(ShortWaitMillis)
            composeRule.onNodeWithText("Global").assertIsDisplayed()
        }
    }
}
