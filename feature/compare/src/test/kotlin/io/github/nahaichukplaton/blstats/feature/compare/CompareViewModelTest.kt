package io.github.nahaichukplaton.blstats.feature.compare

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CompareViewModelTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob

    private val players = FakePlayerRepository()
    private val refreshed = mutableListOf<String>()
    private val refreshForces = mutableListOf<Boolean>()

    /** Пока задан и не завершён, обновление профиля «висит»: так тест ловит состояние посреди фонового обновления. */
    private var refreshGate: CompletableDeferred<Unit>? = null
    private val countingPlayers: PlayerRepository = object : PlayerRepository by players {
        override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> {
            refreshed += id
            refreshForces += force
            refreshGate?.await()
            return players.refreshPlayer(id, force)
        }
    }
    private val scores = FakeScoreRepository()

    /** Карта, которую обновлённые скоры уже не содержат: так тест имитирует исчезновение карты после «Повторить». */
    private var hiddenMap: LeaderboardKey? = null
    private val visibleScores: ScoreRepository = object : ScoreRepository by scores {
        override suspend fun getTopScores(playerId: String, count: Int, force: Boolean): DataResult<List<Score>> =
            when (val result = scores.getTopScores(playerId, count, force)) {
                is DataResult.Success -> DataResult.Success(result.data.filter { it.key != hiddenMap })
                is DataResult.Failure -> result
            }

        override suspend fun getScoreOnMap(playerId: String, key: LeaderboardKey, force: Boolean): DataResult<Score?> =
            if (key == hiddenMap) DataResult.Success(null) else scores.getScoreOnMap(playerId, key, force)
    }
    private lateinit var pins: FakePinnedComparisonRepository
    private var listPrefs: ListPreferencesRepository = FakeListPreferencesRepository()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val cacheEvents = mutableListOf<Pair<String, String>>()

    /** Создаёт модель и подписывается на состояние, как это делает экран. */
    private fun TestScope.viewModel(
        myPlayerId: String? = null,
        pinned: PinnedComparison? = null,
        settle: Boolean = true,
        prefs: ListPreferencesRepository = FakeListPreferencesRepository(),
        handle: SavedStateHandle = SavedStateHandle(),
    ): CompareViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        listPrefs = prefs
        pins = FakePinnedComparisonRepository(pinned)
        val viewModel = CompareViewModel(
            handle,
            countingPlayers,
            FakeMyProfileRepository(myPlayerId),
            pins,
            ComparePlayersUseCase(countingPlayers, visibleScores),
            prefs,
        ) { a, b -> cacheEvents += a to b }
        backgroundScope.launch { viewModel.uiState.collect {} }
        if (settle) advanceUntilIdle()
        return viewModel
    }

    private fun TestScope.pick(viewModel: CompareViewModel, slot: CompareSlot, playerId: String) {
        viewModel.onEvent(CompareEvent.PlayerPicked(slot, playerId))
        advanceUntilIdle()
    }

    @Test
    fun `starts with the saved sort and only-common choice`() = runTest {
        val saved = MapSort.entries.first { it != MapSort.AccuracyDiff }
        val viewModel = viewModel(
            prefs = FakeListPreferencesRepository(mapOf(SortScope.CompareMaps to saved.name), false),
        )

        assertEquals(saved, viewModel.uiState.value.sort)
        assertEquals(false, viewModel.uiState.value.onlyCommon)
    }

    @Test
    fun `defaults to accuracy difference and common maps without saved choice`() = runTest {
        val viewModel = viewModel()

        assertEquals(MapSort.AccuracyDiff, viewModel.uiState.value.sort)
        assertEquals(true, viewModel.uiState.value.onlyCommon)
    }

    @Test
    fun `unknown saved sort name falls back to accuracy difference`() = runTest {
        val viewModel = viewModel(prefs = FakeListPreferencesRepository(mapOf(SortScope.CompareMaps to "Gone")))

        assertEquals(MapSort.AccuracyDiff, viewModel.uiState.value.sort)
    }

    @Test
    fun `selecting a sort saves its name`() = runTest {
        val viewModel = viewModel()
        val sort = MapSort.entries.first { it != MapSort.AccuracyDiff }

        viewModel.onEvent(CompareEvent.SortSelected(sort))
        advanceUntilIdle()

        assertEquals(sort, viewModel.uiState.value.sort)
        assertEquals(sort.name, listPrefs.sortName(SortScope.CompareMaps).first())
    }

    @Test
    fun `changing only-common saves the value`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        advanceUntilIdle()

        assertEquals(false, viewModel.uiState.value.onlyCommon)
        assertEquals(false, listPrefs.compareOnlyCommon.first())
    }

    /** Запись, которая завершается не сразу: успевает попасть под отмену viewModelScope. */
    private class SlowWritePreferences(
        val delegate: FakeListPreferencesRepository = FakeListPreferencesRepository(),
    ) : ListPreferencesRepository by delegate {
        override suspend fun setSortName(scope: SortScope, name: String) {
            delay(WRITE_DELAY_MILLIS)
            delegate.setSortName(scope, name)
        }

        override suspend fun setCompareOnlyCommon(value: Boolean) {
            delay(WRITE_DELAY_MILLIS)
            delegate.setCompareOnlyCommon(value)
        }
    }

    @Test
    fun `choices are saved even if the scope is cancelled right after`() = runTest {
        val prefs = SlowWritePreferences()
        val viewModel = viewModel(prefs = prefs)
        val sort = MapSort.entries.first { it != MapSort.AccuracyDiff }

        viewModel.onEvent(CompareEvent.SortSelected(sort))
        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        runCurrent()
        viewModel.viewModelScope.cancel()
        advanceUntilIdle()

        assertEquals(sort.name, prefs.delegate.sortName(SortScope.CompareMaps).first())
        assertEquals(false, prefs.delegate.compareOnlyCommon.first())
    }

    @Test
    fun `sort chosen before the saved one is read is not overwritten`() = runTest {
        val saved = MapSort.entries.first { it != MapSort.AccuracyDiff }
        val viewModel = viewModel(
            settle = false,
            prefs = FakeListPreferencesRepository(mapOf(SortScope.CompareMaps to saved.name), false),
        )

        viewModel.onEvent(CompareEvent.SortSelected(MapSort.AccuracyDiff))
        advanceUntilIdle()

        assertEquals(MapSort.AccuracyDiff, viewModel.uiState.value.sort)
        // Переключатель пользователь не трогал, поэтому берётся сохранённый.
        assertEquals(false, viewModel.uiState.value.onlyCommon)
        assertEquals(MapSort.AccuracyDiff.name, listPrefs.sortName(SortScope.CompareMaps).first())
    }

    @Test
    fun `switch chosen before the saved one is read is not overwritten`() = runTest {
        val saved = MapSort.entries.first { it != MapSort.AccuracyDiff }
        val viewModel = viewModel(
            settle = false,
            prefs = FakeListPreferencesRepository(mapOf(SortScope.CompareMaps to saved.name), false),
        )

        viewModel.onEvent(CompareEvent.OnlyCommonChanged(true))
        advanceUntilIdle()

        assertEquals(true, viewModel.uiState.value.onlyCommon)
        assertEquals(saved, viewModel.uiState.value.sort)
        assertEquals(true, listPrefs.compareOnlyCommon.first())
    }

    @Test
    fun `opening a highlight is left to navigation`() = runTest {
        val viewModel = viewModel()
        val before = viewModel.uiState.value

        viewModel.onEvent(CompareEvent.OpenHighlight(scoreId = 1L, mapHash = "abc"))
        advanceUntilIdle()

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `starts empty when no profile is pinned`() = runTest {
        assertEquals(CompareUiState(), viewModel().uiState.value)
    }

    @Test
    fun `pinned profile is placed into the first slot`() = runTest {
        val state = viewModel(myPlayerId = alice.id).uiState.value

        assertEquals(SlotState.Selected(alice.id, alice), state.playerA)
        assertEquals(SlotState.Empty, state.playerB)
        assertEquals(ComparisonState.Idle, state.comparison)
    }

    @Test
    fun `picked player is loaded into the slot`() = runTest {
        val viewModel = viewModel()

        pick(viewModel, CompareSlot.B, bob.id)

        assertEquals(SlotState.Selected(bob.id, bob), viewModel.uiState.value.playerB)
        assertEquals(ComparisonState.Idle, viewModel.uiState.value.comparison)
    }

    @Test
    fun `comparison starts when both players are picked`() = runTest {
        val viewModel = viewModel()

        pick(viewModel, CompareSlot.A, alice.id)
        pick(viewModel, CompareSlot.B, bob.id)

        val loaded = viewModel.uiState.value.comparison as ComparisonState.Loaded
        assertEquals(alice, loaded.result.playerA)
        assertEquals(bob, loaded.result.playerB)
        assertEquals(2, loaded.result.commonMaps.size)
    }

    @Test
    fun `choosing the second player fetches each profile once`() = runTest {
        val viewModel = viewModel()
        pick(viewModel, CompareSlot.A, alice.id)
        refreshed.clear()

        pick(viewModel, CompareSlot.B, bob.id)

        assertEquals(listOf(alice.id, bob.id), refreshed.sorted())
    }

    @Test
    fun `same player in both slots is not compared`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)

        pick(viewModel, CompareSlot.B, alice.id)

        assertEquals(ComparisonState.SamePlayer, viewModel.uiState.value.comparison)
    }

    @Test
    fun `replacing a player runs a new comparison`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, alice.id)

        pick(viewModel, CompareSlot.B, bob.id)

        val loaded = viewModel.uiState.value.comparison as ComparisonState.Loaded
        assertEquals(bob, loaded.result.playerB)
    }

    @Test
    fun `swapping exchanges slots and the loaded result without reloading`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        scores.error = DataError.Network

        viewModel.onEvent(CompareEvent.SwapPlayers)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(SlotState.Selected(bob.id, bob), state.playerA)
        assertEquals(SlotState.Selected(alice.id, alice), state.playerB)
        val loaded = state.comparison as ComparisonState.Loaded
        assertEquals(bob, loaded.result.playerA)
        assertEquals(1, loaded.result.winsA)
        assertEquals(1, loaded.result.winsB)
    }

    @Test
    fun `swapping with one player picked just moves them`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)

        viewModel.onEvent(CompareEvent.SwapPlayers)
        advanceUntilIdle()

        assertEquals(SlotState.Empty, viewModel.uiState.value.playerA)
        assertEquals(SlotState.Selected(alice.id, alice), viewModel.uiState.value.playerB)
        assertEquals(ComparisonState.Idle, viewModel.uiState.value.comparison)
    }

    private fun CompareViewModel.maps() =
        (uiState.value.comparison as ComparisonState.Loaded).result.maps

    @Test
    fun `opening the stats of a map puts it into the state and closing clears it`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        val map = viewModel.maps().first()

        assertNull(viewModel.uiState.value.openedMap)

        viewModel.onEvent(CompareEvent.OpenMapStats(map.key))
        advanceUntilIdle()
        assertEquals(map, viewModel.uiState.value.openedMap)

        viewModel.onEvent(CompareEvent.CloseMapStats)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.openedMap)
    }

    @Test
    fun `an opened map stays open when the table filter hides it`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        advanceUntilIdle()
        val map = viewModel.maps().first { !it.isCommon }
        viewModel.onEvent(CompareEvent.OpenMapStats(map.key))

        viewModel.onEvent(CompareEvent.OnlyCommonChanged(true))
        viewModel.onEvent(CompareEvent.QueryChanged("no such map"))
        advanceUntilIdle()

        assertEquals(map, viewModel.uiState.value.openedMap)
    }

    @Test
    fun `after a swap the opened map shows the sides the other way round`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        val map = viewModel.maps().first { it.isCommon }
        viewModel.onEvent(CompareEvent.OpenMapStats(map.key))
        advanceUntilIdle()

        viewModel.onEvent(CompareEvent.SwapPlayers)
        advanceUntilIdle()

        val opened = checkNotNull(viewModel.uiState.value.openedMap)
        assertEquals(map.scoreB, opened.scoreA)
        assertEquals(map.scoreA, opened.scoreB)
        val result = (viewModel.uiState.value.comparison as ComparisonState.Loaded).result
        assertEquals(bob, result.playerA)
        assertEquals(opened.scoreA?.playerId, result.playerA.id)
    }

    @Test
    fun `picking another player closes the opened map`() = runTest {
        val carol = alice.copy(id = "76561190000000003", name = "Carol")
        players.setRemotePlayer(carol)
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        viewModel.onEvent(CompareEvent.OpenMapStats(viewModel.maps().first().key))
        advanceUntilIdle()

        pick(viewModel, CompareSlot.B, carol.id)

        assertNull(viewModel.uiState.value.openedMap)
    }

    @Test
    fun `retry of the same pair keeps the opened map open`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        val map = viewModel.maps().first()
        viewModel.onEvent(CompareEvent.OpenMapStats(map.key))
        advanceUntilIdle()

        viewModel.onEvent(CompareEvent.Retry)
        runCurrent()
        assertEquals(map, viewModel.uiState.value.openedMap)
        advanceUntilIdle()

        assertEquals(map, viewModel.uiState.value.openedMap)
    }

    @Test
    fun `an opened map that disappears from the refreshed result gives a closed window`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        val map = viewModel.maps().first()
        viewModel.onEvent(CompareEvent.OpenMapStats(map.key))
        advanceUntilIdle()
        assertEquals(map, viewModel.uiState.value.openedMap)

        hiddenMap = map.key
        viewModel.onEvent(CompareEvent.Retry)
        advanceUntilIdle()

        assertTrue(viewModel.maps().none { it.key == map.key })
        assertNull(viewModel.uiState.value.openedMap)
    }

    @Test
    fun `a map is not shown before the comparison is loaded`() = runTest {
        val viewModel = viewModel()
        val key = SampleData.scores[0].key

        viewModel.onEvent(CompareEvent.OpenMapStats(key))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.openedMap)
    }

    @Test
    fun `failure is shown and retry repeats the comparison`() = runTest {
        scores.error = DataError.Network
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)

        assertEquals(ComparisonState.Failed(DataError.Network), viewModel.uiState.value.comparison)

        scores.error = null
        viewModel.onEvent(CompareEvent.Retry)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `sort and filter change the visible maps`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)

        assertEquals(2, viewModel.uiState.value.visibleMaps.size)

        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        viewModel.onEvent(CompareEvent.SortSelected(MapSort.PpA))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MapSort.PpA, state.sort)
        assertEquals(listOf(1L, 2L, 3L), state.visibleMaps.map { it.scoreA?.id })
    }

    @Test
    fun `query filters the table but not the wins`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        advanceUntilIdle()
        val before = viewModel.uiState.value
        val resultBefore = (before.comparison as ComparisonState.Loaded).result

        viewModel.onEvent(CompareEvent.QueryChanged("zzz-no-such-map"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("zzz-no-such-map", state.query)
        assertTrue(before.visibleMaps.isNotEmpty())
        assertTrue(state.visibleMaps.isEmpty())
        assertEquals(resultBefore, (state.comparison as ComparisonState.Loaded).result)
    }

    @Test
    fun `pinned pair fills both slots and starts the comparison`() = runTest {
        val state = viewModel(pinned = PinnedComparison(alice.id, bob.id)).uiState.value

        assertEquals(SlotState.Selected(alice.id, alice), state.playerA)
        assertEquals(SlotState.Selected(bob.id, bob), state.playerB)
        assertTrue(state.comparison is ComparisonState.Loaded)
        assertEquals(PinState.Pinned, state.pin)
    }

    @Test
    fun `a pair opened by a link replaces the current selection and compares`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)

        viewModel.onEvent(CompareEvent.OpenPair(bob.id, alice.id))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(SlotState.Selected(bob.id, bob), state.playerA)
        assertEquals(SlotState.Selected(alice.id, alice), state.playerB)
        assertTrue(state.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `a finished comparison tells the widget that the cache changed`() = runTest {
        val viewModel = viewModel()
        pick(viewModel, CompareSlot.A, alice.id)
        pick(viewModel, CompareSlot.B, bob.id)

        assertEquals(listOf(alice.id to bob.id), cacheEvents.distinct())
    }

    @Test
    fun `pinned pair wins over the pinned profile`() = runTest {
        val state = viewModel(myPlayerId = bob.id, pinned = PinnedComparison(alice.id, bob.id)).uiState.value

        assertEquals(SlotState.Selected(alice.id, alice), state.playerA)
        assertEquals(SlotState.Selected(bob.id, bob), state.playerB)
    }

    @Test
    fun `pin is unavailable until two different players are picked`() = runTest {
        val viewModel = viewModel()
        assertEquals(PinState.Unavailable, viewModel.uiState.value.pin)

        pick(viewModel, CompareSlot.A, alice.id)
        assertEquals(PinState.Unavailable, viewModel.uiState.value.pin)

        pick(viewModel, CompareSlot.B, bob.id)
        assertEquals(PinState.CanPin, viewModel.uiState.value.pin)
    }

    @Test
    fun `toggling pin stores the current pair and toggling again clears it`() = runTest {
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)

        viewModel.onEvent(CompareEvent.TogglePin)
        advanceUntilIdle()

        assertEquals(PinnedComparison(alice.id, bob.id), pins.pinned.first())
        assertEquals(PinState.Pinned, viewModel.uiState.value.pin)

        viewModel.onEvent(CompareEvent.TogglePin)
        advanceUntilIdle()

        assertNull(pins.pinned.first())
        assertEquals(PinState.CanPin, viewModel.uiState.value.pin)
    }

    @Test
    fun `swapping players keeps the pair pinned`() = runTest {
        val viewModel = viewModel(pinned = PinnedComparison(alice.id, bob.id))

        viewModel.onEvent(CompareEvent.SwapPlayers)
        advanceUntilIdle()

        assertEquals(SlotState.Selected(bob.id, bob), viewModel.uiState.value.playerA)
        assertEquals(PinState.Pinned, viewModel.uiState.value.pin)
    }

    @Test
    fun `picking another player offers to replace the pin`() = runTest {
        val carol = alice.copy(id = "76561190000000003", name = "Carol")
        players.setRemotePlayer(carol)
        val viewModel = viewModel(pinned = PinnedComparison(alice.id, bob.id))

        pick(viewModel, CompareSlot.B, carol.id)

        assertEquals(PinState.CanPin, viewModel.uiState.value.pin)

        viewModel.onEvent(CompareEvent.TogglePin)
        advanceUntilIdle()

        assertEquals(PinnedComparison(alice.id, carol.id), pins.pinned.first())
        assertEquals(PinState.Pinned, viewModel.uiState.value.pin)
    }

    @Test
    fun `a player picked before the pinned pair is read is not overwritten`() = runTest {
        val carol = alice.copy(id = "76561190000000003", name = "Carol")
        players.setRemotePlayer(carol)
        val viewModel = viewModel(pinned = PinnedComparison(alice.id, bob.id), settle = false)

        viewModel.onEvent(CompareEvent.PlayerPicked(CompareSlot.B, carol.id))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(SlotState.Selected(carol.id, carol), state.playerB)
        assertEquals(SlotState.Empty, state.playerA)
        assertEquals(ComparisonState.Idle, state.comparison)
        assertEquals(PinState.Unavailable, state.pin)
    }

    @Test
    fun `a cached pair shows the result at once and refreshes in the background`() = runTest {
        val primed = viewModel(pinned = PinnedComparison(alice.id, bob.id))
        val cached = (primed.uiState.value.comparison as ComparisonState.Loaded).result
        refreshGate = CompletableDeferred()

        val reopened = viewModel(pinned = PinnedComparison(alice.id, bob.id), settle = false)
        runCurrent()

        assertEquals(ComparisonState.Loaded(cached, refreshing = true), reopened.uiState.value.comparison)

        refreshGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(ComparisonState.Loaded(cached), reopened.uiState.value.comparison)
    }

    @Test
    fun `a pair without cache shows loading first`() = runTest {
        refreshGate = CompletableDeferred()
        val viewModel = viewModel(pinned = PinnedComparison(alice.id, bob.id), settle = false)
        runCurrent()

        assertEquals(ComparisonState.Loading, viewModel.uiState.value.comparison)

        refreshGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `a failed background refresh keeps the cached result and reports the error once`() = runTest {
        val primed = viewModel(pinned = PinnedComparison(alice.id, bob.id))
        val cached = (primed.uiState.value.comparison as ComparisonState.Loaded).result
        val reopened = viewModel(pinned = PinnedComparison(alice.id, bob.id))
        players.error = DataError.Network
        scores.error = DataError.Network

        reopened.onEvent(CompareEvent.Retry)
        advanceUntilIdle()

        assertEquals(
            ComparisonState.Loaded(cached, refreshing = false, refreshError = DataError.Network),
            reopened.uiState.value.comparison,
        )

        reopened.onEvent(CompareEvent.RefreshErrorShown)
        advanceUntilIdle()

        assertEquals(ComparisonState.Loaded(cached), reopened.uiState.value.comparison)
    }

    @Test
    fun `retry refreshes a fresh pair again`() = runTest {
        val viewModel = viewModel(pinned = PinnedComparison(alice.id, bob.id))
        val before = refreshed.size

        viewModel.onEvent(CompareEvent.Retry)
        advanceUntilIdle()

        assertTrue(refreshed.size > before)
        assertTrue(viewModel.uiState.value.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `swapping players during a background refresh restarts it with the new order`() = runTest {
        viewModel(pinned = PinnedComparison(alice.id, bob.id))
        refreshGate = CompletableDeferred()
        val reopened = viewModel(pinned = PinnedComparison(alice.id, bob.id), settle = false)
        runCurrent()

        reopened.onEvent(CompareEvent.SwapPlayers)
        runCurrent()
        val swapped = reopened.uiState.value.comparison as ComparisonState.Loaded
        assertTrue(swapped.refreshing)
        assertEquals(bob, swapped.result.playerA)

        refreshGate?.complete(Unit)
        advanceUntilIdle()

        val final = reopened.uiState.value.comparison as ComparisonState.Loaded
        assertEquals(false, final.refreshing)
        assertEquals(bob, final.result.playerA)
    }

    @Test
    fun `swapping players while a forced retry is loading keeps it forced`() = runTest {
        scores.error = DataError.Network
        val viewModel = viewModel(myPlayerId = alice.id)
        pick(viewModel, CompareSlot.B, bob.id)
        assertTrue(viewModel.uiState.value.comparison is ComparisonState.Failed)
        scores.error = null
        refreshGate = CompletableDeferred()
        viewModel.onEvent(CompareEvent.Retry)
        runCurrent()
        assertEquals(ComparisonState.Loading, viewModel.uiState.value.comparison)
        // Считаем только запросы после swap: до него «Повторить» уже обновил обоих игроков с force = true.
        refreshForces.clear()

        viewModel.onEvent(CompareEvent.SwapPlayers)
        runCurrent()
        refreshGate?.complete(Unit)
        advanceUntilIdle()

        // По одному запросу на каждого игрока новой пары, и оба принудительные.
        assertEquals(listOf(true, true), refreshForces)
        assertTrue(viewModel.uiState.value.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `swapping players during a forced refresh keeps it forced`() = runTest {
        viewModel(pinned = PinnedComparison(alice.id, bob.id))
        refreshGate = CompletableDeferred()
        val reopened = viewModel(pinned = PinnedComparison(alice.id, bob.id), settle = false)
        runCurrent()
        reopened.onEvent(CompareEvent.Retry)
        runCurrent()
        // Считаем только запросы после swap; ожидаем по одному force = true на каждого игрока новой пары.
        refreshForces.clear()

        reopened.onEvent(CompareEvent.SwapPlayers)
        runCurrent()
        refreshGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(true, true), refreshForces)
        assertEquals(bob, (reopened.uiState.value.comparison as ComparisonState.Loaded).result.playerA)
    }

    @Test
    fun `a pinned player that cannot be loaded gives an error and the pair can be unpinned`() = runTest {
        players.error = DataError.Network
        val viewModel = viewModel(pinned = PinnedComparison(alice.id, bob.id))

        val state = viewModel.uiState.value
        assertEquals(ComparisonState.Failed(DataError.Network), state.comparison)
        assertEquals(PinState.Pinned, state.pin)

        viewModel.onEvent(CompareEvent.TogglePin)
        advanceUntilIdle()

        assertNull(pins.pinned.first())
    }

    @Test
    fun `a saved pair is restored and compared instead of the pinned one`() = runTest {
        val handle = SavedStateHandle()
        viewModel(handle = handle).onEvent(CompareEvent.OpenPair(bob.id, carol().id))

        val state = viewModel(pinned = PinnedComparison(alice.id, bob.id), handle = handle).uiState.value

        assertEquals(bob.id to carol().id, state.pair())
        assertTrue(state.comparison is ComparisonState.Loaded)
        assertEquals(PinState.CanPin, state.pin)
    }

    @Test
    fun `a pair is restored in the order left by a swap`() = runTest {
        val handle = SavedStateHandle()
        val pinned = PinnedComparison(alice.id, bob.id)
        viewModel(pinned = pinned, handle = handle).onEvent(CompareEvent.SwapPlayers)

        val state = viewModel(pinned = pinned, handle = handle).uiState.value

        assertEquals(bob.id to alice.id, state.pair())
        assertEquals(bob, (state.comparison as ComparisonState.Loaded).result.playerA)
    }

    @Test
    fun `a pair is restored with the replaced player`() = runTest {
        val handle = SavedStateHandle()
        val pinned = PinnedComparison(alice.id, bob.id)
        pick(viewModel(pinned = pinned, handle = handle), CompareSlot.B, carol().id)

        val state = viewModel(pinned = pinned, handle = handle).uiState.value

        assertEquals(alice.id to carol().id, state.pair())
        assertTrue(state.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `only the second slot saved keeps the first one empty`() = runTest {
        val handle = SavedStateHandle()
        viewModel(myPlayerId = alice.id, handle = handle).onEvent(CompareEvent.SwapPlayers)

        val state = viewModel(myPlayerId = alice.id, handle = handle).uiState.value

        assertEquals(SlotState.Empty, state.playerA)
        assertEquals(SlotState.Selected(alice.id, alice), state.playerB)
        assertEquals(ComparisonState.Idle, state.comparison)
    }

    @Test
    fun `a single restored player is loaded when the database does not have it`() = runTest {
        val handle = SavedStateHandle()
        players.error = DataError.Network
        pick(viewModel(handle = handle), CompareSlot.B, bob.id)
        players.error = null

        val state = viewModel(handle = handle).uiState.value

        assertEquals(SlotState.Selected(bob.id, bob), state.playerB)
    }

    @Test
    fun `a player picked right after restoring joins the saved one`() = runTest {
        val handle = SavedStateHandle()
        pick(viewModel(handle = handle), CompareSlot.A, bob.id)

        // Процесс умер на экране выбора: игрок приходит сразу после создания модели.
        val restored = viewModel(pinned = PinnedComparison(alice.id, bob.id), settle = false, handle = handle)
        pick(restored, CompareSlot.B, carol().id)

        assertEquals(bob.id to carol().id, restored.uiState.value.pair())
        assertTrue(restored.uiState.value.comparison is ComparisonState.Loaded)
    }

    @Test
    fun `route arguments in the same handle are not a saved choice`() = runTest {
        val handle = SavedStateHandle(mapOf("playerA" to bob.id, "playerB" to carol().id))

        val state = viewModel(pinned = PinnedComparison(alice.id, bob.id), handle = handle).uiState.value

        assertEquals(alice.id to bob.id, state.pair())
        assertEquals(bob.id, handle.get<String>("playerA"))
        assertEquals(carol().id, handle.get<String>("playerB"))
    }

    private fun carol() = alice.copy(id = "76561190000000003", name = "Carol").also(players::setRemotePlayer)

    private fun CompareUiState.pair() =
        (playerA as? SlotState.Selected)?.playerId to (playerB as? SlotState.Selected)?.playerId
}

private const val WRITE_DELAY_MILLIS = 1_000L
