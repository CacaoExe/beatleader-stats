package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val FRAME_MS = 16

/** Хватает на самую нижнюю строку: задержка 60 + 6 * 40 мс и ещё 300 мс анимации. */
private const val SETTLE_FRAMES = 60

private const val TITLE = 0
private const val TOP_PP = 6
private const val LAST_INDEX = 6
private const val SCORE = 1
private const val SUMMARY = 2
private const val FIRST_ROW = 3

private fun player(id: String) = Player(
    id = id,
    name = "Name $id",
    avatarUrl = null,
    country = "UA",
    pp = 100.0,
    rank = 10,
    countryRank = 1,
    stats = null,
)

private fun stateOf(idA: String, idB: String): CompareUiState {
    val a = player(idA)
    val b = player(idB)
    return CompareUiState(
        playerA = SlotState.Selected(a.id, a),
        playerB = SlotState.Selected(b.id, b),
        comparison = ComparisonState.Loaded(ComparisonResult(playerA = a, playerB = b, maps = emptyList())),
    )
}

private fun ComposeTestRule.advanceFrames(count: Int) {
    repeat(count) {
        mainClock.advanceTimeByFrame()
        onRoot(useUnmergedTree = true).fetchSemanticsNode()
    }
}

/** Строки показателей: у каждой своя подпись (тег по номеру) и два значения. */
private val ROWS = FIRST_ROW..LAST_INDEX

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h3000dp")
class StatEntranceTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(state: MutableState<CompareUiState>) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = {}) }
        }
    }

    private fun node(index: Int) =
        composeRule.onNodeWithTag(statEntranceTag(index), useUnmergedTree = true).fetchSemanticsNode()

    private fun alpha(index: Int) = node(index).config[StatEntranceAlphaKey]()

    private fun nodeByTag(tag: String) =
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()

    private fun alphaOf(tag: String) = nodeByTag(tag).config[StatEntranceAlphaKey]()

    private fun offsetOf(tag: String) = nodeByTag(tag).config[StatEntranceOffsetKey]()

    /** Значения, которые меняют сторону при перестановке: счёт и оба значения каждой строки показателей. */
    private fun movingTags(): List<String> = listOf(statEntranceTag(SCORE)) +
        ROWS.flatMap { listOf(statEntranceValueTag(it, left = true), statEntranceValueTag(it, left = false)) }

    /** Текст, который при перестановке стоит на месте: заголовок, сводка и подписи строк. */
    private fun stillTags(): List<String> =
        (listOf(TITLE, SUMMARY) + ROWS).map { statEntranceTag(it) }

    private fun assertValuesHidden() {
        for (tag in movingTags()) {
            assertEquals("alpha $tag", 0f, alphaOf(tag), 0.001f)
            assertTrue("offset $tag above the final place", offsetOf(tag) < 0f)
        }
    }

    private fun assertStillTextStays() {
        for (tag in stillTags()) {
            assertEquals("alpha $tag", 1f, alphaOf(tag), 0.001f)
            assertEquals("offset $tag", 0f, offsetOf(tag), 0.001f)
        }
    }

    private fun assertEverythingSettled() {
        for (tag in movingTags() + stillTags()) {
            assertEquals("alpha $tag", 1f, alphaOf(tag), 0.001f)
            assertEquals("offset $tag", 0f, offsetOf(tag), 0.001f)
        }
    }

    private fun assertEverythingHidden() {
        for (tag in movingTags() + stillTags()) {
            assertEquals("alpha $tag", 0f, alphaOf(tag), 0.001f)
            assertTrue("offset $tag above the final place", offsetOf(tag) < 0f)
        }
    }

    private fun offset(index: Int) = node(index).config[StatEntranceOffsetKey]()

    @Test
    fun `text starts transparent and above its place, then settles`() {
        show(mutableStateOf(stateOf("1", "2")))

        composeRule.advanceFrames(1)
        assertEverythingHidden()

        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()
    }

    @Test
    fun `lower lines start later than upper ones`() {
        show(mutableStateOf(stateOf("1", "2")))

        // Около 200 мс: заголовок (старт на 60 мс) уже идёт, строка top pp (старт на 300 мс) ещё нет.
        composeRule.advanceFrames(200 / FRAME_MS)
        assertTrue(alpha(TITLE) > 0f)
        assertTrue(offset(TITLE) < 0f)
        assertEquals(0f, alpha(TOP_PP), 0.001f)
        assertTrue(alpha(TITLE) > alpha(TOP_PP))
    }

    @Test
    fun `swapping the players replays only the values in staircase order`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()

        state.value = stateOf("2", "1")
        composeRule.advanceFrames(2)
        assertValuesHidden()
        assertStillTextStays()

        // Около 200 мс: счёт уже идёт, значения нижней строки ещё нет; неподвижный текст стоит.
        composeRule.advanceFrames(200 / FRAME_MS)
        assertTrue(alphaOf(statEntranceTag(SCORE)) > 0f)
        assertEquals(0f, alphaOf(statEntranceValueTag(TOP_PP, left = true)), 0.001f)
        assertEquals(0f, alphaOf(statEntranceValueTag(TOP_PP, left = false)), 0.001f)
        assertStillTextStays()

        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()
    }

    @Test
    fun `swapping the players during the first entrance shows the labels at once`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        // Около 200 мс первого показа: подписи верхних строк наполовину видны, нижние ещё скрыты.
        composeRule.advanceFrames(200 / FRAME_MS)
        assertTrue(alpha(TITLE) < 1f)

        state.value = stateOf("2", "1")
        composeRule.advanceFrames(2)
        // Подписи не застряли: полное появление оборвано, они видны и на месте.
        assertStillTextStays()
        assertValuesHidden()

        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()
    }

    private fun cardBounds(tag: String) =
        composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun `swapping the players does not move the card plates`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        composeRule.advanceFrames(SETTLE_FRAMES)
        val wins = cardBounds(CompareWinsCardTag)
        val stats = cardBounds(CompareStatsCardTag)

        state.value = stateOf("2", "1")
        // Текст в этот момент ещё в движении: плашки стоят на месте.
        composeRule.advanceFrames(200 / FRAME_MS)
        assertTrue(alphaOf(statEntranceTag(SCORE)) < 1f)
        assertEquals(wins, cardBounds(CompareWinsCardTag))
        assertEquals(stats, cardBounds(CompareStatsCardTag))
    }

    @Test
    fun `restoring the state after a swap does not replay the entrance`() {
        val state = mutableStateOf(stateOf("1", "2"))
        val tester = StateRestorationTester(composeRule)
        composeRule.mainClock.autoAdvance = false
        tester.setContent { BlStatsTheme { CompareScreen(state = state.value, onEvent = {}) } }
        composeRule.advanceFrames(SETTLE_FRAMES)
        state.value = stateOf("2", "1")
        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()

        composeRule.mainClock.autoAdvance = true
        tester.emulateSavedInstanceStateRestore()
        composeRule.mainClock.autoAdvance = false
        composeRule.advanceFrames(1)
        assertEverythingSettled()
    }

    @Test
    fun `a new pair of players plays the entrance again`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        composeRule.advanceFrames(SETTLE_FRAMES)

        state.value = stateOf("1", "3")
        composeRule.advanceFrames(3)
        assertEverythingHidden()

        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()
    }

    private fun loadingState(idA: String, idB: String) = CompareUiState(
        playerA = SlotState.Selected(idA, player(idA)),
        playerB = SlotState.Selected(idB, player(idB)),
        comparison = ComparisonState.Loading,
    )

    @Test
    fun `swapping the players through a reload replays the entrance`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        composeRule.advanceFrames(SETTLE_FRAMES)

        state.value = loadingState("2", "1")
        composeRule.advanceFrames(3)
        state.value = stateOf("2", "1")
        composeRule.advanceFrames(1)
        assertValuesHidden()
        assertStillTextStays()
        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()
    }

    @Test
    fun `reloading the same order does not replay the entrance`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        composeRule.advanceFrames(SETTLE_FRAMES)

        state.value = loadingState("1", "2")
        composeRule.advanceFrames(3)
        state.value = stateOf("1", "2")
        composeRule.advanceFrames(3)
        assertEverythingSettled()
    }

    @Test
    fun `a new pair after a reload plays the entrance again`() {
        val state = mutableStateOf(stateOf("1", "2"))
        show(state)
        composeRule.advanceFrames(SETTLE_FRAMES)

        state.value = loadingState("1", "3")
        composeRule.advanceFrames(3)
        state.value = stateOf("1", "3")
        composeRule.advanceFrames(3)
        assertEverythingHidden()
        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()
    }

    @Test
    fun `restoring the state of the same pair does not replay the entrance`() {
        val tester = StateRestorationTester(composeRule)
        composeRule.mainClock.autoAdvance = false
        tester.setContent {
            BlStatsTheme { CompareScreen(state = stateOf("1", "2"), onEvent = {}) }
        }
        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEverythingSettled()

        // Восстановление требует свободных часов: на ручных emulate не пересоздаёт композицию.
        composeRule.mainClock.autoAdvance = true
        tester.emulateSavedInstanceStateRestore()
        composeRule.mainClock.autoAdvance = false
        composeRule.advanceFrames(1)
        assertEverythingSettled()
    }
}

private const val FIRST_STATS_INDEX = 3
private const val STATS_ITEM = 2
private const val SLOTS_ITEM = 0

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h300dp")
class StatEntranceSmallViewportTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun alphaOrNull(index: Int): Float? =
        composeRule.onAllNodesWithTag(statEntranceTag(index), useUnmergedTree = true)
            .fetchSemanticsNodes().firstOrNull()?.config?.get(StatEntranceAlphaKey)?.invoke()

    private fun alphaByTag(tag: String): Float? =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNodes().firstOrNull()?.config?.get(StatEntranceAlphaKey)?.invoke()

    private fun scrollToItem(index: Int) {
        composeRule.onNode(hasScrollAction()).performScrollToIndex(index)
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
    }

    @Test
    fun `stats card below the fold plays its own entrance when scrolled into view`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { BlStatsTheme { CompareScreen(state = stateOf("1", "2"), onEvent = {}) } }
        composeRule.advanceFrames(SETTLE_FRAMES)
        // Карточка показателей за экраном: не скомпонована.
        assertNull(alphaOrNull(FIRST_STATS_INDEX))

        scrollToItem(STATS_ITEM)
        assertEquals(0f, alphaOrNull(FIRST_STATS_INDEX)!!, 0.001f)
        composeRule.advanceFrames(SETTLE_FRAMES)
        assertEquals(1f, alphaOrNull(FIRST_STATS_INDEX)!!, 0.001f)
    }

    @Test
    fun `scrolling away and back after a swap does not replay the entrance`() {
        val state = mutableStateOf(stateOf("1", "2"))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { BlStatsTheme { CompareScreen(state = state.value, onEvent = {}) } }
        composeRule.advanceFrames(SETTLE_FRAMES)
        scrollToItem(STATS_ITEM)
        composeRule.advanceFrames(SETTLE_FRAMES)

        state.value = stateOf("2", "1")
        composeRule.advanceFrames(2)
        assertEquals(0f, alphaByTag(statEntranceValueTag(FIRST_STATS_INDEX, left = true))!!, 0.001f)
        composeRule.advanceFrames(SETTLE_FRAMES)

        scrollToItem(SLOTS_ITEM)
        composeRule.advanceFrames(SETTLE_FRAMES)
        scrollToItem(STATS_ITEM)
        assertEquals(1f, alphaOrNull(FIRST_STATS_INDEX)!!, 0.001f)
    }
}
