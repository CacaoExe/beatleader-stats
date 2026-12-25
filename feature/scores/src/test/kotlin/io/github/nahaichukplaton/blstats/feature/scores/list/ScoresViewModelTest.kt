package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Проверяет, какие списки модель запрашивает у репозитория. Порядок и состав самих списков —
 * ответственность репозитория и проверяется в его тестах.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScoresViewModelTest {
    private val repository = RecordingScoreRepository(FakeScoreRepository())
    private val alice = SampleData.alice
    private val bob = SampleData.bob

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Создаёт модель и подписывается на список, как это делает экран. */
    private fun TestScope.viewModel(
        playerId: String = alice.id,
        preferences: ListPreferencesRepository = FakeListPreferencesRepository(),
    ): ScoresViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val viewModel = ScoresViewModel(
            SavedStateHandle(mapOf(ScoresViewModel.ARG_PLAYER_ID to playerId)),
            repository,
            preferences,
        )
        backgroundScope.launch { viewModel.scores.collect {} }
        runCurrent()
        return viewModel
    }

    @Test
    fun `starts with the newest scores of the player`() = runTest {
        val viewModel = viewModel()

        assertEquals(ScoresUiState(sort = ScoreSort.Recent), viewModel.uiState.value)
        assertEquals(listOf(Triple(alice.id, ScoreSort.Recent, null)), repository.requests)
    }

    @Test
    fun `starts with the saved sort and requests the list once with it`() = runTest {
        val preferences = FakeListPreferencesRepository(mapOf(SortScope.Scores to ScoreSort.Accuracy.name))
        val viewModel = viewModel(preferences = preferences)

        assertEquals(ScoreSort.Accuracy, viewModel.uiState.value.sort)
        assertEquals(listOf(Triple(alice.id, ScoreSort.Accuracy, null)), repository.requests)
    }

    @Test
    fun `unknown saved sort name falls back to the date`() = runTest {
        val preferences = FakeListPreferencesRepository(mapOf(SortScope.Scores to "Removed"))
        val viewModel = viewModel(preferences = preferences)

        assertEquals(ScoreSort.Recent, viewModel.uiState.value.sort)
        assertEquals(listOf(Triple(alice.id, ScoreSort.Recent, null)), repository.requests)
    }

    @Test
    fun `selecting a sort saves its name`() = runTest {
        val preferences = FakeListPreferencesRepository()
        val viewModel = viewModel(preferences = preferences)

        viewModel.onEvent(ScoresEvent.SortSelected(ScoreSort.Stars))
        runCurrent()

        assertEquals(ScoreSort.Stars.name, preferences.sortName(SortScope.Scores).first())
    }

    @Test
    fun `saved pp sort is kept`() = runTest {
        val preferences = FakeListPreferencesRepository(mapOf(SortScope.Scores to ScoreSort.Top.name))
        val viewModel = viewModel(preferences = preferences)

        assertEquals(ScoresUiState(sort = ScoreSort.Top), viewModel.uiState.value)
        assertEquals(listOf(Triple(alice.id, ScoreSort.Top, null)), repository.requests)
    }

    @Test
    fun `list is not requested until the saved sort is read`() = runTest {
        val preferences = GatedPreferences()
        val viewModel = viewModel(preferences = preferences)

        assertTrue(repository.requests.isEmpty())
        assertTrue(viewModel.uiState.value.sortPending)

        preferences.emit(ScoreSort.Rank.name)
        runCurrent()

        assertFalse(viewModel.uiState.value.sortPending)
        assertEquals(listOf(Triple(alice.id, ScoreSort.Rank, null)), repository.requests)
    }

    @Test
    fun `sort chosen before the saved one is read is not overwritten`() = runTest {
        val preferences = GatedPreferences()
        val viewModel = viewModel(preferences = preferences)

        viewModel.onEvent(ScoresEvent.SortSelected(ScoreSort.Top))
        runCurrent()
        preferences.emit(ScoreSort.Rank.name)
        runCurrent()

        assertEquals(ScoreSort.Top, viewModel.uiState.value.sort)
        assertEquals(listOf(Triple(alice.id, ScoreSort.Top, null)), repository.requests)
        assertEquals(listOf(ScoreSort.Top.name), preferences.written)
    }

    @Test
    fun `write survives cancelling the view model scope`() = runTest {
        val preferences = SlowWritePreferences()
        val viewModel = viewModel(preferences = preferences)

        viewModel.onEvent(ScoresEvent.SortSelected(ScoreSort.Stars))
        viewModel.viewModelScope.cancel()
        advanceTimeBy(20)
        runCurrent()

        assertEquals(listOf(ScoreSort.Stars.name), preferences.written)
    }

    @Test
    fun `another profile starts with the sort saved by the first one`() = runTest {
        val preferences = FakeListPreferencesRepository()
        val first = viewModel(preferences = preferences)
        first.onEvent(ScoresEvent.SortSelected(ScoreSort.Mistakes))
        runCurrent()

        val second = viewModel(playerId = bob.id, preferences = preferences)

        assertEquals(ScoreSort.Mistakes, second.uiState.value.sort)
        assertEquals(Triple(bob.id, ScoreSort.Mistakes, null), repository.requests.last())
    }

    @Test
    fun `nothing is requested until the list is observed`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        ScoresViewModel(
            SavedStateHandle(mapOf(ScoresViewModel.ARG_PLAYER_ID to alice.id)),
            repository,
            FakeListPreferencesRepository(),
        )
        runCurrent()

        assertTrue(repository.requests.isEmpty())
    }

    @Test
    fun `selecting pp switches the list to the top scores`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(ScoresEvent.SortSelected(ScoreSort.Top))
        runCurrent()

        assertEquals(ScoresUiState(sort = ScoreSort.Top), viewModel.uiState.value)
        val expected = listOf(Triple(alice.id, ScoreSort.Recent, null), Triple(alice.id, ScoreSort.Top, null))
        assertEquals(expected, repository.requests)
    }

    @Test
    fun `selecting the current tab again does not reload the list`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(ScoresEvent.SortSelected(ScoreSort.Recent))
        runCurrent()

        assertEquals(listOf(Triple(alice.id, ScoreSort.Recent, null)), repository.requests)
    }

    @Test
    fun `second observer reuses the cached list`() = runTest {
        val viewModel = viewModel()

        backgroundScope.launch { viewModel.scores.collect {} }
        runCurrent()

        assertEquals(listOf(Triple(alice.id, ScoreSort.Recent, null)), repository.requests)
    }

    @Test
    fun `requests scores of the player from the route`() = runTest {
        viewModel(playerId = bob.id)

        assertEquals(listOf(Triple(bob.id, ScoreSort.Recent, null)), repository.requests)
    }

    private fun TestScope.type(viewModel: ScoresViewModel, query: String) {
        viewModel.onEvent(ScoresEvent.QueryChanged(query))
        runCurrent()
    }

    private fun TestScope.settle() {
        advanceTimeBy(SearchDebounce)
        runCurrent()
    }

    @Test
    fun `typing shows the query at once and searches after a pause`() = runTest {
        val viewModel = viewModel()

        type(viewModel, "lo")
        assertEquals("lo", viewModel.uiState.value.query)
        advanceTimeBy(399)
        runCurrent()
        assertEquals(listOf(Triple(alice.id, ScoreSort.Recent, null)), repository.requests)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(Triple(alice.id, ScoreSort.Recent, "lo"), repository.requests.last())
    }

    @Test
    fun `only the last query of a quick burst is searched`() = runTest {
        val viewModel = viewModel()

        listOf("l", "lo", "lov", "love").forEach {
            type(viewModel, it)
            advanceTimeBy(100)
            runCurrent()
        }
        settle()

        val searches = repository.requests.filter { it.third != null }
        assertEquals(listOf(Triple(alice.id, ScoreSort.Recent, "love")), searches)
    }

    @Test
    fun `whitespace-only query shows the plain list`() = runTest {
        val viewModel = viewModel()

        type(viewModel, "   ")
        settle()

        assertTrue(repository.requests.none { it.third != null })
    }

    @Test
    fun `query is trimmed before searching`() = runTest {
        val viewModel = viewModel()

        type(viewModel, "  love ")
        settle()

        assertEquals(Triple(alice.id, ScoreSort.Recent, "love"), repository.requests.last())
    }

    @Test
    fun `clearing the query returns to the plain list at once`() = runTest {
        val viewModel = viewModel()
        type(viewModel, "love")
        settle()

        type(viewModel, "")

        assertEquals(Triple(alice.id, ScoreSort.Recent, null), repository.requests.last())
    }

    @Test
    fun `changing the sort keeps the search`() = runTest {
        val viewModel = viewModel()
        type(viewModel, "love")
        settle()

        viewModel.onEvent(ScoresEvent.SortSelected(ScoreSort.Rank))
        runCurrent()

        assertEquals(Triple(alice.id, ScoreSort.Rank, "love"), repository.requests.last())
    }

    @Test
    fun `retyping the same query does not reload`() = runTest {
        val viewModel = viewModel()
        type(viewModel, "love")
        settle()
        val before = repository.requests.size

        type(viewModel, "lov")
        advanceTimeBy(100)
        type(viewModel, "love")
        settle()

        assertEquals(before, repository.requests.size)
    }
}

/** Сохранённое имя приходит только после [emit], чтобы проверять гонку с выбором пользователя. */
private class GatedPreferences : ListPreferencesRepository {
    private val names = MutableSharedFlow<String?>(replay = 1)
    val written = mutableListOf<String>()

    suspend fun emit(name: String?) = names.emit(name)

    override fun sortName(scope: SortScope): Flow<String?> = names

    override suspend fun setSortName(scope: SortScope, name: String) {
        written += name
    }

    override val compareOnlyCommon: Flow<Boolean?> = MutableSharedFlow()

    override suspend fun setCompareOnlyCommon(value: Boolean) = Unit

    override val leaderboardCountry: Flow<Boolean?> = MutableSharedFlow()

    override suspend fun setLeaderboardCountry(value: Boolean) = Unit
}

/** Запись приостанавливается, поэтому отмена области попадает в середину записи. */
private class SlowWritePreferences : ListPreferencesRepository {
    val written = mutableListOf<String>()

    override fun sortName(scope: SortScope): Flow<String?> = flowOf(null)

    override suspend fun setSortName(scope: SortScope, name: String) {
        delay(10)
        written += name
    }

    override val compareOnlyCommon: Flow<Boolean?> = MutableSharedFlow()

    override suspend fun setCompareOnlyCommon(value: Boolean) = Unit

    override val leaderboardCountry: Flow<Boolean?> = MutableSharedFlow()

    override suspend fun setLeaderboardCountry(value: Boolean) = Unit
}

/** Запоминает, какие списки запрашивались, остальное делегирует [delegate]. */
private class RecordingScoreRepository(
    private val delegate: ScoreRepository,
) : ScoreRepository by delegate {
    val requests = mutableListOf<Triple<String, ScoreSort, String?>>()

    override fun observeScores(playerId: String, sort: ScoreSort, search: String?): Flow<PagingData<Score>> {
        requests += Triple(playerId, sort, search)
        return delegate.observeScores(playerId, sort, search)
    }
}
