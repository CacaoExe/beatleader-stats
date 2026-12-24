package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.data.repository.clanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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

private const val Debounce = ClanRankingViewModel.DebounceMillis

@OptIn(ExperimentalCoroutinesApi::class)
class ClanRankingViewModelTest {
    private val repository = FakeClanRepository(clans = SampleClans.summaries)

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun rankingTest(
        preferences: ListPreferencesRepository = FakeListPreferencesRepository(),
        clans: ClanRepository = repository,
        body: suspend TestScope.(ClanRankingViewModel) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ClanRankingViewModel(clans, preferences)
        runCurrent()
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    private fun savedSort(sort: ClanSort) =
        FakeListPreferencesRepository(initialSortNames = mapOf(SortScope.ClanRanking to sort.name))

    /** Сохранённая сортировка читается, только когда откроют [gate]. */
    private fun gated(gate: CompletableDeferred<Unit>, stored: ListPreferencesRepository) =
        object : ListPreferencesRepository by stored {
            override fun sortName(scope: SortScope): Flow<String?> = flow {
                gate.await()
                emitAll(stored.sortName(scope))
            }
        }

    @Test
    fun `ranking is the clan list by captured maps`() = rankingTest { viewModel ->
        assertEquals(SampleClans.summaries, viewModel.ranking.value?.clans?.asSnapshot())
        assertEquals(ClanSort.Captured, viewModel.uiState.value.sort)
        assertEquals(listOf(ClanSort.Captured to ""), repository.rankingQueries)
    }

    @Test
    fun `nothing is requested until the saved sort is read`() {
        val gate = CompletableDeferred<Unit>()
        rankingTest(preferences = gated(gate, savedSort(ClanSort.Pp))) { viewModel ->
            assertNull(viewModel.uiState.value.sort)
            assertNull(viewModel.ranking.value)
            assertEquals(0, repository.rankingRequests)

            gate.complete(Unit)
            runCurrent()

            assertEquals(ClanSort.Pp, viewModel.uiState.value.sort)
            assertEquals(listOf(ClanSort.Pp to ""), repository.rankingQueries)
        }
    }

    @Test
    fun `sort chosen before the saved one is read wins`() {
        val gate = CompletableDeferred<Unit>()
        rankingTest(preferences = gated(gate, savedSort(ClanSort.Pp))) { viewModel ->
            viewModel.onEvent(ClanRankingEvent.SortSelected(ClanSort.Players))
            gate.complete(Unit)
            runCurrent()

            assertEquals(ClanSort.Players, viewModel.uiState.value.sort)
            assertEquals(listOf(ClanSort.Players to ""), repository.rankingQueries)
        }
    }

    @Test
    fun `chosen sort reloads the ranking and is saved`() {
        val preferences = FakeListPreferencesRepository()
        rankingTest(preferences = preferences) { viewModel ->
            viewModel.onEvent(ClanRankingEvent.SortSelected(ClanSort.AverageRank))
            runCurrent()

            assertEquals(ClanRankingQuery(ClanSort.AverageRank), viewModel.ranking.value?.query)
            assertEquals(ClanSort.AverageRank to "", repository.rankingQueries.last())
            assertEquals(ClanSort.AverageRank, preferences.clanSort().first())
        }
    }

    @Test
    fun `sort is saved even if the screen is closed right away`() {
        val write = CompletableDeferred<Unit>()
        val stored = FakeListPreferencesRepository()
        val slow = object : ListPreferencesRepository by stored {
            override suspend fun setSortName(scope: SortScope, name: String) {
                write.await()
                stored.setSortName(scope, name)
            }
        }
        rankingTest(preferences = slow) { viewModel ->
            viewModel.onEvent(ClanRankingEvent.SortSelected(ClanSort.Pp))
            runCurrent()
            viewModel.viewModelScope.cancel()
            write.complete(Unit)
            runCurrent()

            assertEquals(ClanSort.Pp, stored.clanSort().first())
        }
    }

    @Test
    fun `search waits for a pause, is trimmed and keeps the sort`() =
        rankingTest(preferences = savedSort(ClanSort.Pp)) { viewModel ->
            viewModel.onEvent(ClanRankingEvent.QueryChanged(" ca"))
            advanceTimeBy(Debounce - 1)
            viewModel.onEvent(ClanRankingEvent.QueryChanged(" cat "))
            advanceTimeBy(Debounce)
            // Задержка считается от последней буквы, её последняя миллисекунда ещё не прошла.
            assertEquals(listOf(ClanSort.Pp to ""), repository.rankingQueries)
            assertEquals(" cat ", viewModel.uiState.value.query)

            runCurrent()

            assertEquals(listOf(ClanSort.Pp to "", ClanSort.Pp to "cat"), repository.rankingQueries)
            assertEquals(ClanRankingQuery(ClanSort.Pp, "cat"), viewModel.ranking.value?.query)
        }

    @Test
    fun `cleared search returns the whole ranking at once`() = rankingTest { viewModel ->
        viewModel.onEvent(ClanRankingEvent.QueryChanged("cat"))
        advanceTimeBy(Debounce + 1)

        viewModel.onEvent(ClanRankingEvent.QueryChanged(""))
        runCurrent()

        assertEquals(ClanRankingQuery(ClanSort.Captured), viewModel.ranking.value?.query)
    }

    @Test
    fun `search key skips the pause`() = rankingTest { viewModel ->
        viewModel.onEvent(ClanRankingEvent.QueryChanged("cat"))
        viewModel.onEvent(ClanRankingEvent.SearchSubmitted)
        runCurrent()

        assertEquals(ClanSort.Captured to "cat", repository.rankingQueries.last())
        advanceTimeBy(Debounce * 2)
        assertEquals(2, repository.rankingRequests)
    }

    @Test
    fun `spaces and an unchanged query do not reload`() = rankingTest { viewModel ->
        viewModel.onEvent(ClanRankingEvent.QueryChanged("   "))
        advanceTimeBy(Debounce + 1)
        viewModel.onEvent(ClanRankingEvent.QueryChanged("c"))
        viewModel.onEvent(ClanRankingEvent.QueryChanged(""))
        advanceTimeBy(Debounce + 1)

        assertEquals(1, repository.rankingRequests)
    }

    @Test
    fun `too long query is cut without breaking an emoji`() = rankingTest { viewModel ->
        val fits = "a".repeat(ClanRankingViewModel.MaxQueryLength - 1)

        viewModel.onEvent(ClanRankingEvent.QueryChanged(fits + "\uD83D\uDC31"))

        assertEquals(fits, viewModel.uiState.value.query)
    }

    @Test
    fun `my clans follow the repository`() = rankingTest { viewModel ->
        assertEquals(emptyList<ClanSummary>(), viewModel.uiState.value.myClans)

        repository.myClans.value = listOf(SampleClans.catt)
        runCurrent()

        assertEquals(listOf(SampleClans.catt), viewModel.uiState.value.myClans)
        assertEquals(1, repository.rankingRequests)
    }

    @Test
    fun `ranking does not wait for my clans`() {
        val silent = object : ClanRepository by repository {
            override fun observeMyClans(): Flow<List<ClanSummary>> = flow { awaitCancellation() }
        }
        rankingTest(preferences = savedSort(ClanSort.Accuracy), clans = silent) { viewModel ->
            assertEquals(ClanSort.Accuracy, viewModel.uiState.value.sort)
            assertEquals(SampleClans.summaries, viewModel.ranking.value?.clans?.asSnapshot())
            assertEquals(emptyList<ClanSummary>(), viewModel.uiState.value.myClans)
        }
    }

    @Test
    fun `retry loads missing my clans and leaves the shown ones alone`() {
        // Третий ответ не нужен: показанный блок не перезагружается, и новый сбой сети его не уберёт.
        val answers = listOf(emptyList(), listOf(SampleClans.ukr), SampleClans.summaries)
        var requests = 0
        val flaky = object : ClanRepository by repository {
            override fun observeMyClans(): Flow<List<ClanSummary>> = flow {
                emit(answers[requests++])
                awaitCancellation()
            }
        }
        rankingTest(clans = flaky) { viewModel ->
            assertEquals(SampleClans.summaries, viewModel.ranking.value?.clans?.asSnapshot())

            viewModel.onEvent(ClanRankingEvent.Retry)
            runCurrent()
            assertEquals(listOf(SampleClans.ukr), viewModel.uiState.value.myClans)

            viewModel.onEvent(ClanRankingEvent.Retry)
            runCurrent()
            assertEquals(listOf(SampleClans.ukr), viewModel.uiState.value.myClans)
            assertEquals(2, requests)
        }
    }
}
