package io.github.nahaichukplaton.blstats.feature.compare

import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Сортировка и «только общие карты» во временном сравнении: пара пришла из маршрута (виджет, «Compare with me»). */
@OptIn(ExperimentalCoroutinesApi::class)
class TemporaryComparisonTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val players = FakePlayerRepository()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        routeA: String?,
        routeB: String?,
        prefs: FakeListPreferencesRepository,
    ): CompareViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = CompareViewModel(
            savedStateHandle = SavedStateHandle(mapOf("playerA" to routeA, "playerB" to routeB)),
            playerRepository = players,
            myProfileRepository = FakeMyProfileRepository(),
            pinnedComparisonRepository = FakePinnedComparisonRepository(),
            comparePlayers = ComparePlayersUseCase(players, FakeScoreRepository()),
            listPreferences = prefs,
            comparisonCache = { _, _ -> },
        )
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        return viewModel
    }

    @Test
    fun `it starts with the saved choices but does not save new ones`() = runTest {
        val prefs = FakeListPreferencesRepository(mapOf(SortScope.CompareMaps to MapSort.PpA.name), false)
        val viewModel = viewModel(alice.id, bob.id, prefs)
        assertEquals(MapSort.PpA, viewModel.uiState.value.sort)
        assertEquals(false, viewModel.uiState.value.onlyCommon)

        viewModel.onEvent(CompareEvent.SortSelected(MapSort.AccuracyDiff))
        viewModel.onEvent(CompareEvent.OnlyCommonChanged(true))
        advanceUntilIdle()

        assertEquals(MapSort.AccuracyDiff, viewModel.uiState.value.sort)
        assertEquals(true, viewModel.uiState.value.onlyCommon)
        assertEquals(MapSort.PpA.name, prefs.sortName(SortScope.CompareMaps).first())
        assertEquals(false, prefs.compareOnlyCommon.first())
    }

    @Test
    fun `it stays temporary after its players change and the pair is pinned`() = runTest {
        val prefs = FakeListPreferencesRepository()
        val viewModel = viewModel(alice.id, bob.id, prefs)
        viewModel.onEvent(CompareEvent.OpenPair(alice.id, bob.id))
        viewModel.onEvent(CompareEvent.SwapPlayers)
        viewModel.onEvent(CompareEvent.PlayerPicked(CompareSlot.A, "3"))
        viewModel.onEvent(CompareEvent.TogglePin)
        advanceUntilIdle()
        assertEquals(PinState.Pinned, viewModel.uiState.value.pin)

        viewModel.onEvent(CompareEvent.SortSelected(MapSort.PpA))
        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        advanceUntilIdle()

        assertNull(prefs.sortName(SortScope.CompareMaps).first())
        assertNull(prefs.compareOnlyCommon.first())
    }

    @Test
    fun `a comparison without a route pair still saves the choices`() = runTest {
        val prefs = FakeListPreferencesRepository()
        val viewModel = viewModel(routeA = null, routeB = null, prefs = prefs)
        viewModel.onEvent(CompareEvent.OpenPair(alice.id, bob.id))
        viewModel.onEvent(CompareEvent.SortSelected(MapSort.PpA))
        viewModel.onEvent(CompareEvent.OnlyCommonChanged(false))
        advanceUntilIdle()

        assertEquals(MapSort.PpA.name, prefs.sortName(SortScope.CompareMaps).first())
        assertEquals(false, prefs.compareOnlyCommon.first())
    }
}
