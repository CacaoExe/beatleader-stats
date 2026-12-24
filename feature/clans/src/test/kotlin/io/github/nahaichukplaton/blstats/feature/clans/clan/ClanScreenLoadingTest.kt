package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val STEP_MILLIS = 1_000L
private const val ROWS = 6
private const val ROW_SPACING = 8

/** Заглушка всей страницы клана: после загрузки блоки остаются на своих местах. Экран высокий, чтобы влезло всё. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h3000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClanScreenLoadingTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private var state by mutableStateOf(ClanUiState(tag = "CATT", header = ClanHeader.Loading, history = null))

    private fun <T : Any> page(items: List<T>): MutableStateFlow<PagingData<T>> {
        val idle = LoadState.NotLoading(endOfPaginationReached = true)
        return MutableStateFlow(PagingData.from(items, sourceLoadStates = LoadStates(idle, idle, idle)))
    }

    private fun show(fontScale: Float = 1f, onEvent: (ClanEvent) -> Unit = {}) {
        // Заглушки мерцают бесконечно, поэтому часы стоят, а кадры идут вручную.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme {
                    val members = remember { page(SampleClans.members) }.collectAsLazyPagingItems()
                    val maps = remember { page(SampleClans.maps) }.collectAsLazyPagingItems()
                    ClanScreen(
                        state = state,
                        members = members.takeIf { state.tab == ClanTab.Members },
                        maps = maps.takeIf { state.tab == ClanTab.Maps },
                        onEvent = onEvent,
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(STEP_MILLIS)
    }

    private fun finishLoading() {
        composeRule.runOnUiThread {
            val details = SampleClans.ukrDetails.copy(summary = SampleClans.catt, description = "Line 1<br>Line 2")
            state = state.copy(header = ClanHeader.Loaded(details))
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(STEP_MILLIS)
    }

    private fun boundsOf(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun rowBounds(text: String): Rect =
        composeRule.onNode(hasText(text, substring = true) and hasClickAction()).fetchSemanticsNode().boundsInRoot

    private fun assertNothingMoves(fontScale: Float, firstRow: String) {
        show(fontScale = fontScale)
        val header = composeRule.onNode(hasContentDescription("Loading clan")).fetchSemanticsNode().boundsInRoot
        val tabs = boundsOf(ClanTabsTag)
        val rows = boundsOf(ClanRowsPlaceholderTag)

        finishLoading()

        assertEquals("header", header, boundsOf(ClanHeaderTag))
        assertEquals("tabs", tabs, boundsOf(ClanTabsTag))
        val row = rowBounds(firstRow)
        assertEquals("first row", rows.top, row.top, 1f)
        assertEquals("row height", (rows.height - ROW_SPACING * (ROWS - 1)) / ROWS, row.height, 1f)
    }

    @Test
    fun `members page keeps its places after loading`() = assertNothingMoves(fontScale = 1f, firstRow = "Alice")

    @Test
    fun `members page keeps its places at font scale 2`() = assertNothingMoves(fontScale = 2f, firstRow = "Alice")

    @Test
    fun `maps page keeps its places after loading`() {
        state = state.copy(tab = ClanTab.Maps)
        assertNothingMoves(fontScale = 1f, firstRow = "Falling Stars")
    }

    @Test
    fun `placeholders do not react to touches and say nothing but one phrase`() {
        val events = mutableListOf<ClanEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithTag(ClanTabsTag).performTouchInput {
            // Вторая вкладка и меню сортировки под ней.
            click(centerRight.copy(x = right * 0.75f, y = height * 0.25f))
            click(centerLeft.copy(x = right * 0.1f, y = height * 0.75f))
        }
        composeRule.mainClock.advanceTimeBy(STEP_MILLIS)

        assertEquals(emptyList<ClanEvent>(), events)
        composeRule.onAllNodes(isPopup()).assertCountEquals(0)
        composeRule.onAllNodes(hasAnyAncestor(hasTestTag(ClanTabsTag)) and hasClickAction()).assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription("Loading", substring = true)).assertCountEquals(1)
    }
}
