package io.github.nahaichukplaton.blstats.feature.search

import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

/** Страницы рейтинга на лидерборде; остальное поведение [SearchViewModel] — в [SearchViewModelTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelPagesTest {
    private val fake = FakePlayerRepository()
    private val repository = RecordingPlayerRepository(fake)
    private val myProfile = FakeMyProfileRepository()
    private val preferences = FakeListPreferencesRepository()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** [count] игроков «на сервере» с местами с 1001: ниже игроков из [SampleData]. */
    private fun addPlayers(count: Int, country: String) = repeat(count) { i ->
        val id = "$country-$i"
        fake.setRemotePlayer(SampleData.alice.copy(id = id, name = id, country = country, rank = 1_001 + i))
    }

    /** То, что осталось бы от экрана после смерти процесса: только содержимое [SavedStateHandle]. */
    private fun SavedStateHandle.afterProcessDeath() = SavedStateHandle(keys().associateWith { get<Any>(it) })

    private fun TestScope.createViewModel(savedStateHandle: SavedStateHandle): SearchViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return SearchViewModel(savedStateHandle, repository, myProfile, preferences)
    }

    private fun TestScope.createLeaderboard() = createViewModel(leaderboardHandle())

    /** Проматывает время и выполняет всё, что на этот момент запланировано. */
    private fun TestScope.advance(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    private fun leaderboardHandle() = SavedStateHandle(mapOf(SearchViewModel.ARG_SHOW_FOLLOWING to false))

    private suspend fun remotePage(page: Int, country: String? = null) =
        TopPlayers.Loaded((fake.topPlayers(country, page) as DataResult.Success).data.players)

    private fun SearchViewModel.place() = uiState.value.run { page to pageCount }

    @Test
    fun `leaderboard opens on the first page and knows how many there are`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()

        assertEquals(1 to 3, viewModel.place())
        assertTrue(viewModel.uiState.value.showsPager)
        assertEquals(listOf(1), repository.topPlayersPages)
    }

    @Test
    fun `a chosen page shows its number and loading at once and then its players`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()

        viewModel.onEvent(SearchEvent.PageSelected(2))

        assertEquals(2 to 3, viewModel.place())
        assertEquals(TopPlayers.Loading, viewModel.uiState.value.topPlayers)

        advance(RankingLoader.PageDelayMillis)

        assertEquals(listOf(1, 2), repository.topPlayersPages)
        assertEquals(remotePage(2), viewModel.uiState.value.topPlayers)
        assertEquals(50, (viewModel.uiState.value.topPlayers as TopPlayers.Loaded).players.size)
    }

    @Test
    fun `quick taps give one request for the last chosen page`() = runTest {
        addPlayers(300, "FR")
        val viewModel = createLeaderboard()
        runCurrent()

        (2..5).forEach { page ->
            viewModel.onEvent(SearchEvent.PageSelected(page))
            advance(RankingLoader.PageDelayMillis - 1)
        }
        advance(1)

        assertEquals(listOf(1, 5), repository.topPlayersPages)
        assertEquals(remotePage(5), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `a slow answer for the old page does not replace the new one`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()
        repository.topPlayersDelayMillis = { 5_000 }
        viewModel.onEvent(SearchEvent.PageSelected(2))
        advance(RankingLoader.PageDelayMillis)
        repository.topPlayersDelayMillis = { 0 }

        viewModel.onEvent(SearchEvent.PageSelected(3))
        advance(10_000)

        assertEquals(listOf(1, 2, 3), repository.topPlayersPages)
        assertEquals(1, repository.cancelledTopPlayers.size)
        assertEquals(3 to 3, viewModel.place())
        assertEquals(remotePage(3), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `a failed page keeps the pager and retry asks for the same page`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()
        fake.error = DataError.Network
        viewModel.onEvent(SearchEvent.PageSelected(3))
        advance(RankingLoader.PageDelayMillis)

        assertEquals(TopPlayers.Failed(DataError.Network), viewModel.uiState.value.topPlayers)
        assertEquals(3 to 3, viewModel.place())
        assertTrue(viewModel.uiState.value.showsPager)

        fake.error = null
        viewModel.onEvent(SearchEvent.RetrySuggestions)
        runCurrent()

        assertEquals(listOf(1, 3, 3), repository.topPlayersPages)
        assertEquals(remotePage(3), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `a failed page can be left for the previous one`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()
        fake.error = DataError.Network
        viewModel.onEvent(SearchEvent.PageSelected(3))
        advance(RankingLoader.PageDelayMillis)

        fake.error = null
        viewModel.onEvent(SearchEvent.PageSelected(2))
        advance(RankingLoader.PageDelayMillis)

        assertEquals(2 to 3, viewModel.place())
        assertEquals(remotePage(2), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `choosing the failed page again reloads it`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()
        fake.error = DataError.Network
        viewModel.onEvent(SearchEvent.PageSelected(3))
        advance(RankingLoader.PageDelayMillis)

        fake.error = null
        viewModel.onEvent(SearchEvent.PageSelected(3))
        runCurrent()

        assertEquals(remotePage(3), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `a page outside the ranking is moved to its edge and the open page is not reloaded`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()

        viewModel.onEvent(SearchEvent.PageSelected(0))
        advance(RankingLoader.PageDelayMillis)
        assertEquals(listOf(1), repository.topPlayersPages)

        viewModel.onEvent(SearchEvent.PageSelected(99))
        advance(RankingLoader.PageDelayMillis)
        assertEquals(listOf(1, 3), repository.topPlayersPages)
        assertEquals(3 to 3, viewModel.place())
    }

    @Test
    fun `switching between the world and the country starts from the first page`() = runTest {
        addPlayers(120, "FR")
        addPlayers(60, "UA")
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()
        viewModel.onEvent(SearchEvent.PageSelected(3))
        advance(RankingLoader.PageDelayMillis)

        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Country))
        runCurrent()

        assertEquals(1 to 2, viewModel.place())
        assertEquals(remotePage(1, "UA"), viewModel.uiState.value.topPlayers)

        viewModel.onEvent(SearchEvent.PageSelected(2))
        advance(RankingLoader.PageDelayMillis)
        assertEquals("UA", repository.topPlayersCountries.last())
        assertEquals(remotePage(2, "UA"), viewModel.uiState.value.topPlayers)

        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Global))
        runCurrent()

        assertEquals(1 to 4, viewModel.place())
        assertEquals(listOf(1, 3, 1, 2, 1), repository.topPlayersPages)
    }

    @Test
    fun `the size of the old ranking is not shown while the new one loads`() = runTest {
        addPlayers(120, "FR")
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()
        repository.topPlayersDelayMillis = { 1_000 }

        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Country))
        runCurrent()

        assertEquals(1 to null, viewModel.place())
        assertFalse(viewModel.uiState.value.showsPager)
    }

    @Test
    fun `a ranking of one page has no pager`() = runTest {
        val viewModel = createLeaderboard()
        runCurrent()

        assertEquals(1 to 1, viewModel.place())
        assertFalse(viewModel.uiState.value.showsPager)
    }

    @Test
    fun `the page is kept while searching and no pager is shown for a query`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createLeaderboard()
        runCurrent()
        viewModel.onEvent(SearchEvent.PageSelected(2))
        advance(RankingLoader.PageDelayMillis)

        viewModel.onEvent(SearchEvent.QueryChanged("b"))
        assertFalse(viewModel.uiState.value.showsPager)
        advance(SearchViewModel.DebounceMillis)
        assertFalse(viewModel.uiState.value.showsPager)
        viewModel.onEvent(SearchEvent.QueryChanged(""))
        runCurrent()

        assertTrue(viewModel.uiState.value.showsPager)
        assertEquals(remotePage(2), viewModel.uiState.value.topPlayers)
        assertEquals(listOf(1, 2), repository.topPlayersPages)
    }

    @Test
    fun `the page is restored after process death with a single request`() = runTest {
        addPlayers(120, "FR")
        val handle = leaderboardHandle()
        val old = createViewModel(handle)
        runCurrent()
        old.onEvent(SearchEvent.PageSelected(3))
        advance(RankingLoader.PageDelayMillis)
        repository.topPlayersPages.clear()

        val viewModel = createViewModel(handle.afterProcessDeath())
        runCurrent()

        assertEquals(listOf(3), repository.topPlayersPages)
        assertEquals(3 to 3, viewModel.place())
        assertEquals(remotePage(3), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `the country page is restored even when my profile has to be loaded first`() = runTest {
        addPlayers(120, "UA")
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val handle = leaderboardHandle()
        val old = createViewModel(handle)
        runCurrent()
        old.onEvent(SearchEvent.PageSelected(2))
        advance(RankingLoader.PageDelayMillis)
        repository.topPlayersPages.clear()
        repository.topPlayersCountries.clear()

        // Профиля в кэше больше нет: страна станет известна только после загрузки.
        val gate = CompletableDeferred<Unit>()
        repository.refreshGate = gate
        repository.forgetCache = true
        val viewModel = createViewModel(handle.afterProcessDeath())
        runCurrent()
        assertTrue(viewModel.uiState.value.rankingPending)
        assertFalse(viewModel.uiState.value.showsPager)
        viewModel.onEvent(SearchEvent.PageSelected(1))
        advance(RankingLoader.PageDelayMillis)
        assertEquals(emptyList<Int>(), repository.topPlayersPages)

        repository.forgetCache = false
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf<String?>("UA"), repository.topPlayersCountries)
        assertEquals(listOf(2), repository.topPlayersPages)
        assertEquals(remotePage(2, "UA"), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `a restored page past the end opens the last page`() = runTest {
        addPlayers(120, "FR")
        val handle = leaderboardHandle()
        RankingPosition(handle).apply {
            open(null)
            goTo(9)
            updatePageCount(9)
        }
        val viewModel = createViewModel(handle)
        runCurrent()

        assertEquals(listOf(9, 3), repository.topPlayersPages)
        assertEquals(3 to 3, viewModel.place())
        assertEquals(remotePage(3), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `a restored page that fails to load still has the pager`() = runTest {
        addPlayers(120, "FR")
        val handle = leaderboardHandle()
        RankingPosition(handle).apply {
            open(null)
            goTo(2)
            updatePageCount(3)
        }
        fake.error = DataError.Network
        val viewModel = createViewModel(handle)
        runCurrent()

        assertTrue(viewModel.uiState.value.showsPager)
        assertEquals(2 to 3, viewModel.place())
    }

    @Test
    fun `a page saved for another ranking is not restored`() = runTest {
        addPlayers(120, "FR")
        val handle = leaderboardHandle()
        RankingPosition(handle).apply {
            open("UA")
            goTo(2)
            updatePageCount(3)
        }
        createViewModel(handle)
        runCurrent()

        assertEquals(listOf(1), repository.topPlayersPages)
    }

    @Test
    fun `the picker for the comparison has no pages`() = runTest {
        addPlayers(120, "FR")
        val viewModel = createViewModel(SavedStateHandle())
        runCurrent()

        viewModel.onEvent(SearchEvent.PageSelected(2))
        advance(RankingLoader.PageDelayMillis)

        assertEquals(1 to null, viewModel.place())
        assertFalse(viewModel.uiState.value.showsPager)
        assertEquals(listOf(1), repository.topPlayersPages)
    }
}
