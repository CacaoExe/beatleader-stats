package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.RetryHoldMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GlobalMapViewModelTest {
    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Главный поток выполняет всё сразу, а раскладка ждёт своей очереди: видно, что она считается не на главном. */
    private fun TestScope.viewModel(repository: FakeClanRepository): GlobalMapViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        return GlobalMapViewModel(repository, StandardTestDispatcher(testScheduler))
    }

    @Test
    fun `map is laid out off the main thread and then shown`() = runTest {
        val viewModel = viewModel(FakeClanRepository(globalMap = SampleGlobalMap.full))

        assertEquals(GlobalMapUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        val state = viewModel.uiState.value as GlobalMapUiState.Loaded
        assertEquals(3987, state.layout.mapsCount)
    }

    @Test
    fun `answer without maps is the empty state`() = runTest {
        val empty = GlobalMap(points = emptyList(), clans = listOf(SampleGlobalMap.luck))
        val viewModel = viewModel(FakeClanRepository(globalMap = empty))
        advanceUntilIdle()

        assertEquals(GlobalMapUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun `retry after a failure loads the map again`() = runTest {
        val repository = FakeClanRepository(globalMap = SampleGlobalMap.tiny)
        repository.globalMapError = DataError.Network
        val viewModel = viewModel(repository)
        advanceUntilIdle()
        assertEquals(GlobalMapUiState.Failed(DataError.Network), viewModel.uiState.value)

        repository.globalMapError = null
        viewModel.onEvent(GlobalMapEvent.Retry)
        assertEquals(GlobalMapUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(2, repository.globalMapRequests)
        assertEquals(2, (viewModel.uiState.value as GlobalMapUiState.Loaded).layout.mapsCount)
    }

    @Test
    fun `retry shows the loading long enough to notice`() = runTest {
        val repository = FakeClanRepository()
        repository.globalMapError = DataError.Network
        // Первая загрузка ничего не ждёт.
        val viewModel = viewModel(repository)
        assertEquals(GlobalMapUiState.Failed(DataError.Network), viewModel.uiState.value)

        viewModel.onEvent(GlobalMapEvent.Retry)
        advanceTimeBy(RetryHoldMillis)
        assertEquals(GlobalMapUiState.Loading, viewModel.uiState.value)

        runCurrent()
        assertEquals(GlobalMapUiState.Failed(DataError.Network), viewModel.uiState.value)
    }
}
