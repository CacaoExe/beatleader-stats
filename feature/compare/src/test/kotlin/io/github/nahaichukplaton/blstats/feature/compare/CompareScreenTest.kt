package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.nahaichukplaton.blstats.core.designsystem.component.CardActionAnimationMillis
import io.github.nahaichukplaton.blstats.core.designsystem.component.CardActionDividerTag
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Кадры за половину анимации: за один большой скачок часов анимации не успевают стартовать, поэтому идём кадрами. */
private const val HALF_ANIMATION_FRAMES = CardActionAnimationMillis / 2 / 16

private const val REFUSED = "Could not add the widget automatically"

@RunWith(RobolectricTestRunner::class)
class CompareScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<CompareEvent>()

    private fun showEmptyList(maps: List<MapComparison>, onlyCommon: Boolean) {
        val a = player("1")
        val b = player("2")
        val state = CompareUiState(
            playerA = SlotState.Selected(a.id, a),
            playerB = SlotState.Selected(b.id, b),
            comparison = ComparisonState.Loaded(ComparisonResult(a, b, maps = maps)),
            onlyCommon = onlyCommon,
        )
        composeRule.setContent { BlStatsTheme { CompareScreen(state = state, onEvent = { events += it }) } }
    }

    /** Карта, которую играл только игрок A: «Только общие» её скрывает. */
    private val onlyAliceMap = SampleData.scores[0].let {
        MapComparison(it.map, it.difficulty, scoreA = it, scoreB = null)
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `no common maps while others exist suggests choosing All maps`() {
        showEmptyList(listOf(onlyAliceMap), onlyCommon = true)

        composeRule.onNodeWithText("No maps to show").assertIsDisplayed()
        composeRule.onNodeWithText("Choose “All maps”", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `no maps at all with all maps chosen does not suggest the filter that is already on`() {
        showEmptyList(emptyList(), onlyCommon = false)

        composeRule.onNodeWithText("No maps to show").assertIsDisplayed()
        composeRule.onNodeWithText("Neither player has any maps in their top scores.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Choose “All maps”", substring = true).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `no maps at all does not suggest All maps even with the only-common filter on`() {
        showEmptyList(emptyList(), onlyCommon = true)

        composeRule.onNodeWithText("Neither player has any maps in their top scores.").assertIsDisplayed()
        composeRule.onAllNodesWithText("Choose “All maps”", substring = true).assertCountEquals(0)
    }

    @Test
    fun `a pinned pair offers adding a widget`() {
        show(CompareUiState(pin = PinState.Pinned, widgetPinSupported = true))

        composeRule.onNodeWithText("Add widget").performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.AddWidget), events)
    }

    @Test
    fun `the widget action is hidden unless the pair is pinned and the launcher supports widgets`() {
        show(CompareUiState(pin = PinState.CanPin, widgetPinSupported = true))
        composeRule.onNodeWithText("Add widget").assertDoesNotExist()
    }

    @Test
    fun `a launcher refusal while the screen is open shows a message, an old one does not`() {
        var failed by mutableStateOf(true)
        composeRule.setContent {
            BlStatsTheme {
                CompareScreen(
                    state = CompareUiState(pin = PinState.Pinned, widgetPinSupported = true, widgetPinFailed = failed),
                    onEvent = { },
                )
            }
        }
        composeRule.onNodeWithText(REFUSED, substring = true).assertDoesNotExist()

        failed = false
        composeRule.waitForIdle()
        failed = true

        composeRule.onNodeWithText(REFUSED, substring = true).assertExists()
    }

    @Test
    fun `the widget action is hidden without launcher support`() {
        show(CompareUiState(pin = PinState.Pinned, widgetPinSupported = false))
        composeRule.onNodeWithText("Add widget").assertDoesNotExist()
    }

    @Test
    fun `tapping the pin icon of a pinned comparison emits TogglePin and shows the undo snackbar`() {
        show(CompareUiState(pin = PinState.Pinned))

        composeRule.onNodeWithContentDescription("Unpin comparison").performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.TogglePin), events)
        composeRule.onNodeWithText("Comparison unpinned").assertExists()
        composeRule.onNodeWithText("Undo").assertExists()
    }

    @Test
    fun `tapping undo emits TogglePin again`() {
        show(CompareUiState(pin = PinState.Pinned))
        composeRule.onNodeWithContentDescription("Unpin comparison").performClick()

        composeRule.onNodeWithText("Undo").performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.TogglePin, CompareEvent.TogglePin), events)
    }

    @Test
    fun `pinning shows no snackbar`() {
        show(CompareUiState(pin = PinState.CanPin))

        composeRule.onNodeWithContentDescription("Pin comparison").performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.TogglePin), events)
        composeRule.onNodeWithText("Comparison unpinned").assertDoesNotExist()
    }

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

    private fun show(state: CompareUiState) {
        events.clear()
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state, onEvent = { events += it }) }
        }
    }

    private fun loadedState(): CompareUiState {
        val a = player("1")
        val b = player("2")
        return CompareUiState(
            playerA = SlotState.Selected(a.id, a),
            playerB = SlotState.Selected(b.id, b),
            comparison = ComparisonState.Loaded(ComparisonResult(playerA = a, playerB = b, maps = emptyList())),
        )
    }

    private fun stateWithMaps(openedKey: LeaderboardKey? = null): CompareUiState {
        val a = player("1")
        val b = player("2")
        val scores = SampleData.scores
        val maps = listOf(
            MapComparison(scores[1].map, scores[1].difficulty, scoreA = scores[1], scoreB = scores[3]),
            MapComparison(scores[2].map, scores[2].difficulty, scoreA = scores[2], scoreB = scores[4]),
        )
        return CompareUiState(
            playerA = SlotState.Selected(a.id, a),
            playerB = SlotState.Selected(b.id, b),
            comparison = ComparisonState.Loaded(ComparisonResult(playerA = a, playerB = b, maps = maps)),
            openedMapKey = openedKey,
        )
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `Compare stats button of a card opens the stats of that card`() {
        val state = stateWithMaps()
        show(state)

        composeRule.onAllNodesWithText("Compare stats").assertCountEquals(2)
        composeRule.onAllNodesWithText("Compare stats")[1].performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.OpenMapStats(state.visibleMaps[1].key)), events)
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `the sheet is shown only while a map is opened`() {
        show(stateWithMaps())
        composeRule.onNodeWithText("Missed notes", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `the opened map is shown in the sheet`() {
        show(stateWithMaps(openedKey = stateWithMaps().visibleMaps.first().key))

        composeRule.onNodeWithText("Missed notes", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `View Profile button sits inside its own player card`() {
        show(loadedState())

        listOf(CompareSlotATag, CompareSlotBTag).forEach { tag ->
            composeRule.onNode(
                hasTestTag(CardActionDividerTag) and hasAnyAncestor(hasTestTag(tag)),
                useUnmergedTree = true,
            ).assertExists()
            composeRule.onNode(
                hasText("View Profile") and hasAnyAncestor(hasTestTag(tag)),
                useUnmergedTree = true,
            ).assertExists()
        }
        composeRule.onNode(
            hasText("Name 2") and hasAnyAncestor(hasTestTag(CompareSlotATag)),
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    @Test
    fun `tapping the card outside the button picks the player`() {
        show(loadedState())

        composeRule.onNodeWithTag(CompareSlotATag).performTouchInput { click(Offset(width / 2f, 4f)) }
        composeRule.onNodeWithTag(CompareSlotBTag).performTouchInput { click(Offset(width / 2f, 4f)) }

        assertEquals(
            listOf<CompareEvent>(CompareEvent.PickPlayer(CompareSlot.A), CompareEvent.PickPlayer(CompareSlot.B)),
            events,
        )
    }

    @Test
    fun `no View Profile buttons while the comparison is loading`() {
        show(loadedState().copy(comparison = ComparisonState.Loading))

        composeRule.onAllNodesWithText("View Profile").assertCountEquals(0)
        composeRule.onAllNodesWithTag(CardActionDividerTag, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `divider of slot A sweeps from the left wall and of slot B from the right, cards stay equal`() {
        val state = mutableStateOf(loadedState().copy(comparison = ComparisonState.Loading))
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = { events += it }) }
        }
        fun bounds(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        fun divider(tag: String) = composeRule.onNode(
            hasTestTag(CardActionDividerTag) and hasAnyAncestor(hasTestTag(tag)),
            useUnmergedTree = true,
        ).fetchSemanticsNode().boundsInRoot

        composeRule.mainClock.autoAdvance = false
        state.value = loadedState()
        repeat(HALF_ANIMATION_FRAMES) {
            composeRule.mainClock.advanceTimeByFrame()
            // Без обращения к дереву Robolectric не успевает пересобрать раскладку между кадрами.
            composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        }
        val cardA = bounds(CompareSlotATag)
        val cardB = bounds(CompareSlotBTag)
        val midA = divider(CompareSlotATag)
        val midB = divider(CompareSlotBTag)
        assertEquals(cardA.left, midA.left, 0.5f)
        assertTrue(midA.right < cardA.right - 1f)
        assertEquals(cardB.right, midB.right, 0.5f)
        assertTrue(midB.left > cardB.left + 1f)
        assertEquals(cardA.height, cardB.height, 0.5f)
    }

    @Test
    fun `an empty slot has no View Profile button`() {
        val state = loadedState().copy(playerB = SlotState.Empty)
        show(state)

        composeRule.onAllNodesWithText("View Profile").assertCountEquals(1)
        composeRule.onAllNodesWithTag(CardActionDividerTag, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `View Profile buttons open the profile of their own player`() {
        show(loadedState())

        composeRule.onAllNodesWithText("View Profile")[0].performClick()
        composeRule.onAllNodesWithText("View Profile")[1].performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.OpenProfile("1"), CompareEvent.OpenProfile("2")), events)
    }

    private fun entranceMaps(): List<MapComparison> {
        val scores = SampleData.scores
        fun map(a: Int, accA: Double, b: Int, accB: Double) = MapComparison(
            map = scores[a].map,
            difficulty = scores[a].difficulty,
            scoreA = scores[a].copy(accuracy = accA),
            scoreB = scores[b].copy(accuracy = accB),
        )
        // Разница точности 0,10 / 0,05 / 0,02: по умолчанию порядок m0, m1, m2; по точности A — m1, m0, m2.
        return listOf(map(1, 0.90, 3, 0.80), map(2, 0.95, 4, 0.90), map(0, 0.80, 1, 0.78))
    }

    private fun entranceState(sort: MapSort): CompareUiState {
        val a = player("1")
        val b = player("2")
        return CompareUiState(
            playerA = SlotState.Selected(a.id, a),
            playerB = SlotState.Selected(b.id, b),
            comparison = ComparisonState.Loaded(ComparisonResult(playerA = a, playerB = b, maps = entranceMaps())),
            sort = sort,
        )
    }

    private fun advanceFrames(count: Int) {
        repeat(count) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        }
    }

    private fun rowNode(map: MapComparison) =
        composeRule.onNodeWithTag(mapEntranceTag(map.rowKey())).fetchSemanticsNode()

    private fun rowLeft(map: MapComparison) = rowNode(map).boundsInRoot.left

    private fun rowAlpha(map: MapComparison) = rowNode(map).config[MapEntranceAlphaKey]()

    private fun showEntrance(): MutableState<CompareUiState> {
        val state = mutableStateOf(entranceState(MapSort.AccuracyDiff))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = { events += it }) }
        }
        return state
    }

    private fun showEntranceAndSettle(): MutableState<CompareUiState> {
        val state = showEntrance()
        advanceFrames(SETTLE_FRAMES)
        return state
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `the first appearance waits invisible, then slides in from the end side and settles`() {
        showEntrance()
        val (top, _, _) = entranceMaps()

        advanceFrames(BEFORE_DELAY_FRAMES)
        assertEquals(0f, rowAlpha(top), 0.001f)

        advanceFrames(MID_FRAMES - BEFORE_DELAY_FRAMES)
        val midLeft = rowLeft(top)
        assertTrue(rowAlpha(top) > 0f && rowAlpha(top) < 1f)

        advanceFrames(SETTLE_FRAMES)
        val finalLeft = rowLeft(top)
        assertEquals(1f, rowAlpha(top), 0.001f)
        assertTrue(midLeft > finalLeft + 1f)
    }

    private fun refreshingState(refreshing: Boolean, error: DataError? = null) =
        entranceState(MapSort.AccuracyDiff).let { state ->
            val loaded = state.comparison as ComparisonState.Loaded
            state.copy(comparison = loaded.copy(refreshing = refreshing, refreshError = error))
        }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `rows stay visible and do not replay when a fresh result replaces the cached one`() {
        val state = mutableStateOf(refreshingState(refreshing = true))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = { events += it }) }
        }
        advanceFrames(SETTLE_FRAMES)
        val maps = entranceMaps()
        val lefts = maps.map { rowLeft(it) }

        // Те же данные на тех же местах: обновление закончилось.
        state.value = refreshingState(refreshing = false)
        advanceFrames(MID_FRAMES)

        maps.forEachIndexed { index, map ->
            assertEquals(1f, rowAlpha(map), 0.001f)
            assertEquals(lefts[index], rowLeft(map), 0.5f)
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `the refresh indicator appears only after a delay and disappears when the refresh ends`() {
        val state = mutableStateOf(refreshingState(refreshing = true))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = { events += it }) }
        }
        advanceFrames(5)
        composeRule.onAllNodesWithTag(CompareRefreshIndicatorTag).assertCountEquals(0)

        composeRule.mainClock.advanceTimeBy(RefreshIndicatorDelayMillis + 100)
        composeRule.onAllNodesWithTag(CompareRefreshIndicatorTag).assertCountEquals(1)

        state.value = refreshingState(refreshing = false)
        advanceFrames(2)
        composeRule.onAllNodesWithTag(CompareRefreshIndicatorTag).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `a refresh error over the cached result shows a message with retry and reports it shown`() {
        val state = mutableStateOf(refreshingState(refreshing = false))
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = { events += it }) }
        }
        events.clear()

        state.value = refreshingState(refreshing = false, error = DataError.Network)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Could not refresh the comparison").assertExists()
        assertTrue(CompareEvent.RefreshErrorShown in events)

        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(CompareEvent.Retry in events)
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `a map that keeps its place does not animate on sort change`() {
        val state = showEntranceAndSettle()
        val (_, _, stays) = entranceMaps()
        val left = rowLeft(stays)

        state.value = entranceState(MapSort.Accuracy)
        advanceFrames(MID_FRAMES)

        assertEquals(left, rowLeft(stays), 0.5f)
        assertEquals(1f, rowAlpha(stays), 0.001f)
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `a map that moved enters from the end side, mid-animation it is shifted and partly visible`() {
        val state = showEntranceAndSettle()
        val (first, second, _) = entranceMaps()
        val left = rowLeft(first)

        state.value = entranceState(MapSort.Accuracy)
        advanceFrames(MID_FRAMES)

        listOf(first, second).forEach { moved ->
            assertTrue(rowLeft(moved) > left + 1f)
            assertTrue(rowAlpha(moved) > 0f && rowAlpha(moved) < 1f)
        }

        advanceFrames(SETTLE_FRAMES)

        listOf(first, second).forEach { moved ->
            assertEquals(left, rowLeft(moved), 0.5f)
            assertEquals(1f, rowAlpha(moved), 0.001f)
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `a map filtered out and back enters again, the ones that stayed do not`() {
        val scores = SampleData.scores
        fun common(a: Int, b: Int, pp: Double) = MapComparison(
            map = scores[a].map,
            difficulty = scores[a].difficulty,
            scoreA = scores[a].copy(pp = pp),
            scoreB = scores[b],
        )
        // По PP игрока A: y, z, затем x, которую играл только A, поэтому «Только общие» её убирает.
        val y = common(1, 3, pp = 300.0)
        val z = common(2, 4, pp = 200.0)
        val x = MapComparison(scores[0].map, scores[0].difficulty, scoreA = scores[0].copy(pp = 100.0), scoreB = null)
        val a = player("1")
        val b = player("2")
        fun stateWith(onlyCommon: Boolean) = CompareUiState(
            playerA = SlotState.Selected(a.id, a),
            playerB = SlotState.Selected(b.id, b),
            comparison = ComparisonState.Loaded(ComparisonResult(a, b, maps = listOf(y, z, x))),
            sort = MapSort.PpA,
            onlyCommon = onlyCommon,
        )
        val state = mutableStateOf(stateWith(onlyCommon = false))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme { CompareScreen(state = state.value, onEvent = { events += it }) }
        }
        advanceFrames(SETTLE_FRAMES)
        val left = rowLeft(y)

        state.value = stateWith(onlyCommon = true)
        advanceFrames(SETTLE_FRAMES)
        state.value = stateWith(onlyCommon = false)
        advanceFrames(MID_FRAMES)

        assertTrue(rowLeft(x) > left + 1f)
        assertTrue(rowAlpha(x) > 0f && rowAlpha(x) < 1f)
        listOf(y, z).forEach { stayed ->
            assertEquals(left, rowLeft(stayed), 0.5f)
            assertEquals(1f, rowAlpha(stayed), 0.001f)
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `rows enter in a staircase, the upper one earlier`() {
        val state = showEntranceAndSettle()
        val (first, second, _) = entranceMaps()

        state.value = entranceState(MapSort.Accuracy)
        // Верхняя (second) идёт без ступеньки, нижняя (first) ждёт на шаг дольше: в середине анимации верхняя дальше.
        advanceFrames(MID_FRAMES)

        assertTrue(rowAlpha(second) > rowAlpha(first) + 0.05f)
    }
}

/** Кадр тестовых часов Compose. */
private const val FRAME_MILLIS = 16

/** Кадры, которые эффект тратит на ожидание кадра пачки и кадра раздачи позиций до начала задержки. */
private const val EFFECT_START_FRAMES = 2

private const val SETTLE_FRAMES = 70

/** Ещё до конца задержки: карточка прозрачна. */
private const val BEFORE_DELAY_FRAMES = 1

/** Середина анимации самой верхней карточки пачки: задержка без ступенек плюс половина длительности. */
private const val MID_FRAMES =
    ((MapEntranceBaseDelayMillis + MapEntranceDurationMillis / 2) / FRAME_MILLIS).toInt() + EFFECT_START_FRAMES
