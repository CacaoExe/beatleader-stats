package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHoldMillis
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrendingViewModelTest {
    /** Каждая подборка отвечает, когда ей задан ответ; до этого запрос висит. */
    private class ManualCatalog : MapCatalogRepository by FakeMapCatalogRepository() {
        val requests = mutableListOf<TrendingKind>()
        private val answers = TrendingKind.entries
            .associateWith { CompletableDeferred<DataResult<List<TrendingMap>>>() }
            .toMutableMap()

        /** Ответ на текущий запрос; следующий запрос той же подборки снова ждёт. */
        fun answer(kind: TrendingKind, result: DataResult<List<TrendingMap>>) {
            answers.getValue(kind).complete(result)
            answers[kind] = CompletableDeferred()
        }

        override suspend fun getTrending(kind: TrendingKind, count: Int): DataResult<List<TrendingMap>> {
            requests += kind
            return answers.getValue(kind).await()
        }
    }

    private val catalog = ManualCatalog()
    private val savedState = SavedStateHandle()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun trendingTest(body: suspend TestScope.(TrendingViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = TrendingViewModel(savedState, catalog)
        runCurrent()
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    private fun maps(kind: TrendingKind) = SampleData.trendingMaps(kind)
    private fun succeed(kind: TrendingKind) = catalog.answer(kind, DataResult.Success(maps(kind)))
    private fun fail(kind: TrendingKind) = catalog.answer(kind, DataResult.Failure(DataError.Network))
    private fun TrendingViewModel.section(kind: TrendingKind) = uiState.value.sections[kind]

    @Test
    fun `all lists are requested at once and appear as they come`() = trendingTest { viewModel ->
        assertEquals(TrendingKind.entries, catalog.requests)

        succeed(TrendingKind.BeatSaver)
        runCurrent()

        TrendingKind.entries.dropLast(1).forEach { assertEquals(TrendingContent.Loading, viewModel.section(it)) }
        assertEquals(
            TrendingContent.Loaded(maps(TrendingKind.BeatSaver)),
            viewModel.section(TrendingKind.BeatSaver),
        )
    }

    @Test
    fun `failed list keeps the others and is retried alone`() = trendingTest { viewModel ->
        fail(TrendingKind.Week)
        (TrendingKind.entries - TrendingKind.Week).forEach(::succeed)
        runCurrent()
        val others = viewModel.uiState.value.sections - TrendingKind.Week
        val loadedOthers = (TrendingKind.entries - TrendingKind.Week).associateWith { TrendingContent.Loaded(maps(it)) }

        assertEquals(TrendingContent.Failed(DataError.Network), viewModel.section(TrendingKind.Week))
        assertEquals(loadedOthers, others)
        assertNull(viewModel.uiState.value.commonError)

        catalog.requests.clear()
        viewModel.onEvent(TrendingEvent.Retry(TrendingKind.Week))
        // Второе нажатие и повтор загруженной подборки ничего не запрашивают.
        viewModel.onEvent(TrendingEvent.Retry(TrendingKind.Week))
        viewModel.onEvent(TrendingEvent.Retry(TrendingKind.Today))
        runCurrent()
        succeed(TrendingKind.Week)
        advanceTimeBy(RetryHoldMillis)
        assertEquals(TrendingContent.Loading, viewModel.section(TrendingKind.Week))
        assertEquals(others, viewModel.uiState.value.sections - TrendingKind.Week)

        runCurrent()
        assertEquals(listOf(TrendingKind.Week), catalog.requests)
        assertEquals(TrendingContent.Loaded(maps(TrendingKind.Week)), viewModel.section(TrendingKind.Week))
    }

    @Test
    fun `common error appears when every list failed and retries them all`() = trendingTest { viewModel ->
        TrendingKind.entries.dropLast(1).forEach(::fail)
        runCurrent()
        assertNull(viewModel.uiState.value.commonError)

        fail(TrendingKind.entries.last())
        runCurrent()
        assertEquals(DataError.Network, viewModel.uiState.value.commonError)

        catalog.requests.clear()
        viewModel.onEvent(TrendingEvent.RetryAll)
        assertEquals(TrendingUiState(), viewModel.uiState.value)
        runCurrent()
        assertEquals(TrendingKind.entries, catalog.requests)
    }

    @Test
    fun `failures look like loading until one list is loaded or all have failed`() = trendingTest { viewModel ->
        val last = TrendingKind.entries.last()
        val failures = TrendingKind.entries - last
        failures.forEach(::fail)
        runCurrent()
        val waiting = viewModel.uiState.value
        assertEquals(TrendingUiState().sections, waiting.visibleSections)
        assertNull(waiting.commonError)

        val loaded = TrendingContent.Loaded(maps(last))
        val oneLoaded = waiting.copy(sections = waiting.sections + (last to loaded))
        val failed = TrendingContent.Failed(DataError.Network)
        assertEquals(failures.associateWith { failed } + (last to loaded), oneLoaded.visibleSections)
        assertNull(oneLoaded.commonError)

        fail(last)
        runCurrent()
        assertEquals(DataError.Network, viewModel.uiState.value.commonError)
    }

    @Test
    fun `expanded lists survive a restart of the process`() = trendingTest { viewModel ->
        viewModel.onEvent(TrendingEvent.ExpandToggled(TrendingKind.Today))
        viewModel.onEvent(TrendingEvent.ExpandToggled(TrendingKind.TopVoted))
        viewModel.onEvent(TrendingEvent.ExpandToggled(TrendingKind.Today))
        assertEquals(setOf(TrendingKind.TopVoted), viewModel.uiState.value.expanded)

        val restored = TrendingViewModel(savedState, catalog)
        assertEquals(setOf(TrendingKind.TopVoted), restored.uiState.value.expanded)
        restored.viewModelScope.cancel()
    }
}
