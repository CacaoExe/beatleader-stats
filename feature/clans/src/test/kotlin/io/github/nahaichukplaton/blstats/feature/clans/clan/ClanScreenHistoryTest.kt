package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SCROLL_MILLIS = 1_000L
private const val FLAG = "\uD83C\uDDFA\uD83C\uDDE6"
private const val LIST_PADDING = 16f

/** История на экране клана. Правило v2, потому что в этих тестах живёт график Vico. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClanScreenHistoryTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private var state by mutableStateOf(
        ClanUiState(
            tag = "UKR",
            header = ClanHeader.Loaded(SampleClans.ukrDetails),
            history = null,
            historyExpanded = true,
        ),
    )

    /** `false` — поверх экрана открыт другой, например профиль игрока. */
    private var isOpen by mutableStateOf(true)

    private fun show(onEvent: (ClanEvent) -> Unit = {}) {
        val idle = LoadState.NotLoading(endOfPaginationReached = true)
        val players = (1..60).map { SampleData.alice.copy(id = "p$it", name = "Player $it") }
        val mapRows = (1..60).map {
            SampleClans.maps[0].copy(leaderboardId = "m$it", map = SampleData.maps[0].copy(name = "Map $it"))
        }
        composeRule.setContent {
            BlStatsTheme {
                val members = remember {
                    MutableStateFlow(PagingData.from(players, sourceLoadStates = LoadStates(idle, idle, idle)))
                }.collectAsLazyPagingItems()
                val maps = remember {
                    MutableStateFlow(PagingData.from(mapRows, sourceLoadStates = LoadStates(idle, idle, idle)))
                }.collectAsLazyPagingItems()
                // Навигация хранит состояние закрытого экрана так же.
                val stateHolder = rememberSaveableStateHolder()
                if (isOpen) {
                    stateHolder.SaveableStateProvider("clan") {
                        ClanScreen(
                            state = state,
                            members = members.takeIf { state.tab == ClanTab.Members },
                            maps = maps.takeIf { state.tab == ClanTab.Maps },
                            onEvent = onEvent,
                        )
                    }
                }
            }
        }
    }

    private fun tabsTop() = composeRule.onNodeWithText("Members").fetchSemanticsNode().boundsInRoot.top

    /** Заглушка истории мерцает бесконечно, поэтому часы стоят, а кадры идут вручную. */
    private fun showLoadingScrolledBy(pixels: Float) {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(1)
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, pixels) }
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
    }

    private fun finishWithoutHistory() {
        composeRule.runOnUiThread {
            state = state.copy(history = emptyList())
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
    }

    /** История приходит пустой, пока экран закрыт. */
    private fun finishWithoutHistoryWhileAway() {
        switchTo(open = false)
        finishWithoutHistory()
        switchTo(open = true)
    }

    private fun switchTo(open: Boolean) {
        composeRule.runOnUiThread {
            isOpen = open
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
    }

    private fun topOf(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun `the list keeps its place when the history turns out empty behind another screen`() {
        showLoadingScrolledBy(1_000f)
        val before = topOf("$FLAG Player 11")

        finishWithoutHistoryWhileAway()

        assertEquals(before, topOf("$FLAG Player 11"), 1f)
    }

    @Test
    fun `returning to a page without history shifts the list only once`() {
        showLoadingScrolledBy(1_000f)
        finishWithoutHistoryWhileAway()
        val before = topOf("$FLAG Player 11")

        switchTo(open = false)
        switchTo(open = true)

        assertEquals(before, topOf("$FLAG Player 11"), 1f)
    }

    @Test
    fun `returning to a page whose history was on top shows the tabs`() {
        showLoadingScrolledBy(100f)

        finishWithoutHistoryWhileAway()

        assertEquals(LIST_PADDING, topOf("Members"), 1f)
    }

    @Test
    @Config(qualifiers = "w360dp-h200dp")
    fun `tabs are shown when the placeholder that filled a low screen goes away`() {
        showLoadingScrolledBy(100f)
        composeRule.onAllNodes(hasText("Members")).assertCountEquals(0)

        finishWithoutHistory()

        assertEquals(LIST_PADDING, topOf("Members"), 1f)
    }

    private fun assertRowsStay(scrolledBy: Float) {
        showLoadingScrolledBy(scrolledBy)
        val before = tabsTop()

        finishWithoutHistory()

        assertEquals(before, tabsTop(), 1f)
    }

    // Сдвиг зависит от того, сколько заглушки ещё видно: при 100 dp строки прыгали, а при 200 dp нет.
    @Test
    fun `rows stay in place when most of the placeholder was visible`() = assertRowsStay(scrolledBy = 100f)

    @Test
    fun `rows stay in place when the end of the placeholder was visible`() = assertRowsStay(scrolledBy = 200f)

    @Test
    fun `rows move only as far as the header lets them when it was partly visible`() {
        showLoadingScrolledBy(-50f)
        val before = tabsTop()

        finishWithoutHistory()

        // Над строками остаётся одна шапка: она показывается целиком, и ниже строки держать нечем.
        val header = composeRule.onNodeWithTag(ClanHeaderTag).fetchSemanticsNode()
        assertEquals("the header must be shown from its top", 16f, header.positionInRoot.y, 1f)
        assertTrue("tabs moved from $before to ${tabsTop()}", before - tabsTop() < 100f)
    }

    @Test
    fun `at the top of the page the placeholder just goes away`() {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
        val before = tabsTop()

        finishWithoutHistory()

        composeRule.onNodeWithTag(ClanHeaderTag).assertIsDisplayed()
        assertTrue("tabs must move up from $before to ${tabsTop()}", tabsTop() < before)
    }

    @Test
    fun `history switch reports the chosen mode`() {
        val events = mutableListOf<ClanEvent>()
        state = state.copy(history = SampleClans.history)
        show(onEvent = events::add)

        composeRule.onNodeWithText("History").assertIsDisplayed()
        composeRule.onNode(hasText("PP") and isSelectable()).performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.HistoryModeSelected(ClanHistoryMode.Pp)), events)
    }

    /** По самому слову: посередине строки у раскрытой карточки стоит переключатель. */
    private fun tapTitle() =
        composeRule.onNodeWithText("History").performTouchInput { click(centerLeft + Offset(30f, 0f)) }

    @Test
    fun `history is one row until it is expanded`() {
        state = ClanUiState(tag = "UKR", header = state.header, history = SampleClans.history)
        show { event ->
            if (event is ClanEvent.HistoryExpandedChanged) state = state.copy(historyExpanded = event.expanded)
        }
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertDoesNotExist()
        val collapsedTabs = tabsTop()

        tapTitle()
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertIsDisplayed()
        assertTrue("the chart must push the tabs down", tabsTop() - collapsedTabs > 200f)

        tapTitle()
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertDoesNotExist()
        assertEquals(collapsedTabs, tabsTop(), 0f)
    }

    private fun assertTopStaysOnToggle(scroll: () -> Unit) {
        state = state.copy(history = SampleClans.history, historyExpanded = false)
        show { event ->
            if (event is ClanEvent.HistoryExpandedChanged) state = state.copy(historyExpanded = event.expanded)
        }
        scroll()
        composeRule.waitForIdle()
        val before = topOf("History")

        tapTitle()
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertExists()
        assertEquals("expanded", before, topOf("History"), 0f)

        tapTitle()
        composeRule.onNodeWithTag(ClanHistoryChartTag).assertDoesNotExist()
        assertEquals("collapsed", before, topOf("History"), 0f)
    }

    @Test
    fun `the top of the card stays in place at the top of the page`() = assertTopStaysOnToggle(scroll = {})

    @Test
    fun `the top of the card stays in place when it is cut by the edge of the screen`() = assertTopStaysOnToggle {
        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(1)
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, LIST_PADDING + 10f) }
        composeRule.waitForIdle()
        assertEquals(-10f, topOf("History"), 1f)
    }

    private fun assertTabsStayWhenHistoryComes(expanded: Boolean) {
        state = state.copy(historyExpanded = expanded)
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)
        val before = tabsTop()

        composeRule.runOnUiThread {
            state = state.copy(history = SampleClans.history)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(SCROLL_MILLIS)

        composeRule.onNodeWithText("History").assertIsDisplayed()
        assertEquals(before, tabsTop(), 0f)
    }

    @Test
    fun `tabs stay in place when the expanded history comes`() = assertTabsStayWhenHistoryComes(expanded = true)

    @Test
    fun `tabs stay in place when the collapsed history comes`() = assertTabsStayWhenHistoryComes(expanded = false)

    @Test
    fun `rows stay in place when a collapsed placeholder goes away`() {
        state = state.copy(historyExpanded = false)
        assertRowsStay(scrolledBy = 20f)
    }

    @Test
    fun `the list keeps its place when a collapsed history turns out empty behind another screen`() {
        state = state.copy(historyExpanded = false)
        showLoadingScrolledBy(1_000f)
        val row = "$FLAG Player 15"
        val before = topOf(row)

        finishWithoutHistoryWhileAway()

        assertEquals(before, topOf(row), 1f)
    }

    private fun assertTabSwitchShowsTabs(expanded: Boolean) {
        state = state.copy(history = SampleClans.history, historyExpanded = expanded)
        show()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        composeRule.onNodeWithText("Maps").assertDoesNotExist()

        composeRule.runOnIdle { state = state.copy(tab = ClanTab.Maps) }
        composeRule.waitForIdle()

        assertEquals(LIST_PADDING, topOf("Maps"), 1f)
        composeRule.onNodeWithText("Map 1").assertExists()
    }

    @Test
    fun `switching tabs deep in the list returns to the tabs under the expanded history`() =
        assertTabSwitchShowsTabs(expanded = true)

    @Test
    fun `switching tabs deep in the list returns to the tabs under the collapsed history`() =
        assertTabSwitchShowsTabs(expanded = false)

    private data class CardCase(val expanded: Boolean, val mode: ClanHistoryMode, val width: Int, val fontScale: Float)

    /** Одна высота нужна при любой ширине и шрифте: на крупном переключатель переносится под подпись оси. */
    @Test
    @Config(qualifiers = "w420dp-h2000dp")
    fun `placeholder is as high as the card in both states and modes`() {
        val cases = listOf(false, true).flatMap { expanded ->
            listOf(320, 360, 393, 411).flatMap { width ->
                listOf(1f, 1.15f, 1.3f, 1.5f, 1.8f, 2f).flatMap { fontScale ->
                    ClanHistoryMode.entries.map { mode -> CardCase(expanded, mode, width - 32, fontScale) }
                }
            }
        }
        var case by mutableStateOf(cases.first())
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, case.fontScale)) {
                BlStatsTheme {
                    Column(modifier = Modifier.width(case.width.dp)) {
                        ClanHistoryPlaceholder(expanded = case.expanded, modifier = Modifier.testTag("placeholder"))
                        ClanHistoryCard(
                            points = SampleClans.history.chartPoints(),
                            mode = case.mode,
                            expanded = case.expanded,
                            onEvent = {},
                            modifier = Modifier.testTag("card"),
                        )
                    }
                }
            }
        }

        fun height(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().size.height
        val different = cases.mapNotNull { next ->
            composeRule.runOnUiThread {
                case = next
                Snapshot.sendApplyNotifications()
            }
            repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
            "$next: card ${height("card")}, placeholder ${height("placeholder")}"
                .takeIf { height("card") != height("placeholder") }
        }
        assertEquals(emptyList<String>(), different)
    }
}
