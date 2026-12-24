package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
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
        ClanUiState(tag = "UKR", header = ClanHeader.Loaded(SampleClans.ukrDetails), history = null),
    )

    /** `false` — поверх экрана открыт другой, например профиль игрока. */
    private var isOpen by mutableStateOf(true)

    private fun show(onEvent: (ClanEvent) -> Unit = {}) {
        val idle = LoadState.NotLoading(endOfPaginationReached = true)
        val players = (1..60).map { SampleData.alice.copy(id = "p$it", name = "Player $it") }
        composeRule.setContent {
            BlStatsTheme {
                val members = remember {
                    MutableStateFlow(PagingData.from(players, sourceLoadStates = LoadStates(idle, idle, idle)))
                }.collectAsLazyPagingItems()
                // Навигация хранит состояние закрытого экрана так же.
                val stateHolder = rememberSaveableStateHolder()
                if (isOpen) {
                    stateHolder.SaveableStateProvider("clan") {
                        ClanScreen(state = state, members = members, maps = null, onEvent = onEvent)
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

    private fun assertPlaceholderMatchesCard(fontScale: Float) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme {
                    Column {
                        ClanHistoryPlaceholder(modifier = Modifier.testTag("placeholder"))
                        ClanHistoryCard(
                            points = SampleClans.history.chartPoints(),
                            mode = ClanHistoryMode.Captured,
                            onModeSelected = {},
                            modifier = Modifier.testTag("card"),
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        fun height(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().size.height
        assertEquals(height("card"), height("placeholder"))
    }

    @Test
    @Config(qualifiers = "w360dp-h2000dp")
    fun `placeholder is as high as the card`() = assertPlaceholderMatchesCard(fontScale = 1f)

    @Test
    @Config(qualifiers = "w360dp-h2000dp")
    fun `placeholder is as high as the card at font scale 2`() = assertPlaceholderMatchesCard(fontScale = 2f)
}
