package io.github.nahaichukplaton.blstats.feature.search

import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val fake = FakePlayerRepository()
    private val repository = RecordingPlayerRepository(fake)
    private val myProfile = FakeMyProfileRepository()
    private val preferences = FakeListPreferencesRepository()

    private val opponent = FollowedPlayer(id = "76561190000000010", name = "Opponent", avatarUrl = null, mutual = true)
    private val golova = FollowedPlayer(id = "76561190000000011", name = "NSGolova", avatarUrl = null, mutual = false)

    /** Глобальный рейтинг из [FakePlayerRepository]: игроки «на сервере» по возрастанию ранга. */
    private val top = TopPlayers.Loaded(SampleData.players.sortedBy { it.rank })

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        listPreferences: ListPreferencesRepository = preferences,
    ): SearchViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return SearchViewModel(savedStateHandle, repository, myProfile, listPreferences)
    }

    /** Проматывает время и выполняет всё, что на этот момент запланировано. */
    private fun TestScope.advance(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun `starts idle with empty query`() = runTest {
        val viewModel = createViewModel()

        assertEquals(SearchUiState(query = "", results = SearchResults.Idle), viewModel.uiState.value)
    }

    // region Подписки закреплённого профиля

    @Test
    fun `following of the pinned profile is offered while the query is empty`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent, golova)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(
            SearchUiState(
                query = "",
                results = SearchResults.Idle,
                following = FollowingSuggestions.Loaded(listOf(opponent, golova)),
                topPlayers = top,
            ),
            viewModel.uiState.value,
        )
        assertEquals(listOf(SampleData.alice.id), repository.followingRequests)
    }

    @Test
    fun `without a pinned profile nothing is requested and the screen says so`() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(FollowingSuggestions.NoProfile, viewModel.uiState.value.following)
        assertTrue(repository.followingRequests.isEmpty())
    }

    @Test
    fun `following is not requested and stays hidden when the flag is false`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel(SavedStateHandle(mapOf(SearchViewModel.ARG_SHOW_FOLLOWING to false)))
        runCurrent()

        assertEquals(FollowingSuggestions.Hidden, viewModel.uiState.value.following)
        assertTrue(repository.followingRequests.isEmpty())
        assertEquals(top, viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `following is shown by default`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(FollowingSuggestions.Loaded(listOf(opponent)), viewModel.uiState.value.following)
    }

    @Test
    fun `following stays loaded while searching`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()

        viewModel.onEvent(SearchEvent.QueryChanged("bob"))
        advance(SearchViewModel.DebounceMillis)
        viewModel.onEvent(SearchEvent.QueryChanged(""))
        runCurrent()

        assertEquals(SearchResults.Idle, viewModel.uiState.value.results)
        assertEquals(FollowingSuggestions.Loaded(listOf(opponent)), viewModel.uiState.value.following)
        assertEquals(1, repository.followingRequests.size)
    }

    @Test
    fun `pinning another profile replaces the list and unpinning clears it`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        fake.remoteFollowing[SampleData.bob.id] = listOf(golova)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()

        myProfile.setMyPlayerId(SampleData.bob.id)
        runCurrent()

        assertEquals(FollowingSuggestions.Loaded(listOf(golova)), viewModel.uiState.value.following)

        myProfile.setMyPlayerId(null)
        runCurrent()

        assertEquals(FollowingSuggestions.NoProfile, viewModel.uiState.value.following)
    }

    @Test
    fun `failed following is shown and is retried when the query is cleared`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        myProfile.setMyPlayerId(SampleData.alice.id)
        fake.error = DataError.Network
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(FollowingSuggestions.Failed(DataError.Network), viewModel.uiState.value.following)

        fake.error = null
        viewModel.onEvent(SearchEvent.QueryChanged("b"))
        viewModel.onEvent(SearchEvent.QueryChanged(""))
        runCurrent()

        assertEquals(FollowingSuggestions.Loaded(listOf(opponent)), viewModel.uiState.value.following)
        assertEquals(2, repository.followingRequests.size)
    }

    @Test
    fun `retry reloads failed following and top players`() = runTest {
        fake.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        myProfile.setMyPlayerId(SampleData.alice.id)
        fake.error = DataError.Network
        val viewModel = createViewModel()
        runCurrent()

        fake.error = null
        viewModel.onEvent(SearchEvent.RetrySuggestions)

        assertEquals(FollowingSuggestions.Loading, viewModel.uiState.value.following)
        assertEquals(TopPlayers.Loading, viewModel.uiState.value.topPlayers)

        runCurrent()

        assertEquals(FollowingSuggestions.Loaded(listOf(opponent)), viewModel.uiState.value.following)
        assertEquals(top, viewModel.uiState.value.topPlayers)
        assertEquals(2, repository.followingRequests.size)
        assertEquals(2, repository.topPlayersRequests)
    }

    @Test
    fun `retry does not reload what is already loaded`() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.onEvent(SearchEvent.RetrySuggestions)
        runCurrent()

        assertEquals(1, repository.topPlayersRequests)
    }

    // endregion

    // region Глобальный рейтинг

    @Test
    fun `top players are loaded once and stay while searching`() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(top, viewModel.uiState.value.topPlayers)

        viewModel.onEvent(SearchEvent.QueryChanged("bob"))
        advance(SearchViewModel.DebounceMillis)
        viewModel.onEvent(SearchEvent.QueryChanged(""))
        runCurrent()

        assertEquals(top, viewModel.uiState.value.topPlayers)
        assertEquals(1, repository.topPlayersRequests)
    }

    @Test
    fun `failed top players are shown and retried when the query is cleared`() = runTest {
        fake.error = DataError.Network
        val viewModel = createViewModel()
        runCurrent()

        assertEquals(TopPlayers.Failed(DataError.Network), viewModel.uiState.value.topPlayers)

        fake.error = null
        viewModel.onEvent(SearchEvent.QueryChanged("b"))
        viewModel.onEvent(SearchEvent.QueryChanged(""))
        runCurrent()

        assertEquals(top, viewModel.uiState.value.topPlayers)
        assertEquals(2, repository.topPlayersRequests)
    }

    // endregion

    @Test
    fun `query is shown immediately but search waits for debounce`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("ali"))
        advance(SearchViewModel.DebounceMillis - 1)

        assertEquals("ali", viewModel.uiState.value.query)
        assertEquals(SearchResults.Idle, viewModel.uiState.value.results)
        assertTrue(repository.queries.isEmpty())
    }

    @Test
    fun `finds players after debounce`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("ali"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Loaded(listOf(SampleData.alice)), viewModel.uiState.value.results)
        assertEquals(listOf("ali"), repository.queries)
    }

    @Test
    fun `fast typing results in a single request`() = runTest {
        val viewModel = createViewModel()

        listOf("a", "al", "ali", "alic").forEach { query ->
            viewModel.onEvent(SearchEvent.QueryChanged(query))
            advance(SearchViewModel.DebounceMillis / 2)
        }
        advance(SearchViewModel.DebounceMillis)

        assertEquals(listOf("alic"), repository.queries)
        assertEquals(SearchResults.Loaded(listOf(SampleData.alice)), viewModel.uiState.value.results)
    }

    @Test
    fun `shows loading while the request is running`() = runTest {
        repository.searchDelayMillis = { 1_000 }
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("ali"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Loading, viewModel.uiState.value.results)

        advance(1_000)

        assertEquals(SearchResults.Loaded(listOf(SampleData.alice)), viewModel.uiState.value.results)
    }

    @Test
    fun `query is trimmed and blank query does not hit the repository`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("   "))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Idle, viewModel.uiState.value.results)
        assertTrue(repository.queries.isEmpty())

        viewModel.onEvent(SearchEvent.QueryChanged("  bob "))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(listOf("bob"), repository.queries)
    }

    @Test
    fun `whitespace-only change does not repeat the request`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("bob"))
        advance(SearchViewModel.DebounceMillis)
        viewModel.onEvent(SearchEvent.QueryChanged("bob "))
        advance(SearchViewModel.DebounceMillis)

        assertEquals("bob ", viewModel.uiState.value.query)
        assertEquals(listOf("bob"), repository.queries)
    }

    @Test
    fun `no matches gives empty result`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("nobody"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Empty("nobody"), viewModel.uiState.value.results)
    }

    @Test
    fun `the empty result keeps the searched query until a new answer arrives`() = runTest {
        val viewModel = createViewModel()
        viewModel.onEvent(SearchEvent.QueryChanged("nobody"))
        advance(SearchViewModel.DebounceMillis)

        viewModel.onEvent(SearchEvent.QueryChanged("nobody at all"))
        advance(SearchViewModel.DebounceMillis - 1)

        assertEquals("nobody at all", viewModel.uiState.value.query)
        assertEquals(SearchResults.Empty("nobody"), viewModel.uiState.value.results)

        advance(1)

        assertEquals(SearchResults.Empty("nobody at all"), viewModel.uiState.value.results)
    }

    @Test
    fun `a long query is cut in the state and in the request`() = runTest {
        val viewModel = createViewModel()
        val pasted = "a".repeat(SearchViewModel.MaxQueryLength + 50)

        viewModel.onEvent(SearchEvent.QueryChanged(pasted))
        advance(SearchViewModel.DebounceMillis)

        val expected = "a".repeat(SearchViewModel.MaxQueryLength)
        assertEquals(expected, viewModel.uiState.value.query)
        assertEquals(listOf(expected), repository.queries)
        assertEquals(SearchResults.Empty(expected), viewModel.uiState.value.results)
    }

    @Test
    fun `a query at the limit is kept whole`() = runTest {
        val viewModel = createViewModel()
        val exact = "a".repeat(SearchViewModel.MaxQueryLength)

        viewModel.onEvent(SearchEvent.QueryChanged(exact))

        assertEquals(exact, viewModel.uiState.value.query)
    }

    @Test
    fun `the cut does not split a surrogate pair at the limit`() = runTest {
        val viewModel = createViewModel()
        val emoji = "\uD83D\uDE00"
        val head = "a".repeat(SearchViewModel.MaxQueryLength - 1)

        viewModel.onEvent(SearchEvent.QueryChanged(head + emoji + "tail"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(head, viewModel.uiState.value.query)
        assertEquals(listOf(head), repository.queries)
    }

    @Test
    fun `a whole emoji that fits the limit is kept`() = runTest {
        val viewModel = createViewModel()
        val emoji = "\uD83D\uDE00"
        val head = "a".repeat(SearchViewModel.MaxQueryLength - 2)

        viewModel.onEvent(SearchEvent.QueryChanged(head + emoji + "tail"))

        assertEquals(head + emoji, viewModel.uiState.value.query)
    }

    @Test
    fun `failure is shown and retry repeats the request without debounce`() = runTest {
        fake.error = DataError.Network
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("ali"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Failed(DataError.Network), viewModel.uiState.value.results)

        fake.error = null
        viewModel.onEvent(SearchEvent.Retry)
        runCurrent()

        assertEquals(SearchResults.Loaded(listOf(SampleData.alice)), viewModel.uiState.value.results)
        assertEquals(listOf("ali", "ali"), repository.queries)
    }

    @Test
    fun `clearing the query cancels the pending search and returns to idle`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("ali"))
        advance(SearchViewModel.DebounceMillis / 2)
        viewModel.onEvent(SearchEvent.QueryChanged(""))
        advance(SearchViewModel.DebounceMillis * 2)

        assertEquals(
            SearchUiState(
                query = "",
                results = SearchResults.Idle,
                following = FollowingSuggestions.NoProfile,
                topPlayers = top,
            ),
            viewModel.uiState.value,
        )
        assertTrue(repository.queries.isEmpty())
    }

    @Test
    fun `slow response to an old query does not replace the newer result`() = runTest {
        repository.searchDelayMillis = { query -> if (query == "ali") 5_000 else 0 }
        val viewModel = createViewModel()

        viewModel.onEvent(SearchEvent.QueryChanged("ali"))
        advance(SearchViewModel.DebounceMillis)
        viewModel.onEvent(SearchEvent.QueryChanged("bob"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Loaded(listOf(SampleData.bob)), viewModel.uiState.value.results)

        advance(10_000)

        assertEquals(SearchResults.Loaded(listOf(SampleData.bob)), viewModel.uiState.value.results)
    }

    // region Рейтинг страны

    private val frenchman = Player(
        id = "76561190000000099",
        name = "Pierre",
        avatarUrl = null,
        country = "FR",
        pp = 20000.0,
        rank = 5,
        countryRank = 1,
    )

    /** Лидерборд: флаг подписок выключен, как при открытии с главной. */
    private fun TestScope.createLeaderboard(listPreferences: ListPreferencesRepository = preferences) =
        createViewModel(SavedStateHandle(mapOf(SearchViewModel.ARG_SHOW_FOLLOWING to false)), listPreferences)

    @Test
    fun `leaderboard without my profile shows the global list and no switch`() = runTest {
        fake.setRemotePlayer(frenchman)
        val viewModel = createLeaderboard()
        runCurrent()

        val state = viewModel.uiState.value
        assertNull(state.myCountry)
        assertEquals(TopPlayers.Loaded(fake.remoteTop(null)), state.topPlayers)
        assertEquals(listOf<String?>(null), repository.topPlayersCountries)
    }

    @Test
    fun `leaderboard offers the country of my profile and starts global`() = runTest {
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals("UA", state.myCountry)
        assertEquals(RankingScope.Global, state.rankingScope)
        assertEquals(listOf<String?>(null), repository.topPlayersCountries)
    }

    @Test
    fun `switch is hidden when the country of my profile is unknown`() = runTest {
        fake.setRemotePlayer(SampleData.alice.copy(country = ""))
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        assertNull(viewModel.uiState.value.myCountry)
        assertEquals(RankingScope.Global, viewModel.uiState.value.rankingScope)
    }

    @Test
    fun `switch is hidden when my profile fails to load`() = runTest {
        fake.error = DataError.Network
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        assertNull(viewModel.uiState.value.myCountry)
    }

    @Test
    fun `choosing the country requests that country and remembers the choice`() = runTest {
        fake.setRemotePlayer(frenchman)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Country))
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(RankingScope.Country, state.rankingScope)
        assertEquals(listOf<String?>(null, "UA"), repository.topPlayersCountries)
        assertEquals(TopPlayers.Loaded(fake.remoteTop("UA")), state.topPlayers)
        assertTrue(state.topPlayers is TopPlayers.Loaded && frenchman !in state.topPlayers.players)
        assertEquals(true, preferences.leaderboardCountry.first())
    }

    @Test
    fun `choosing global again goes back to the world list`() = runTest {
        fake.setRemotePlayer(frenchman)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()
        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Country))
        runCurrent()

        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Global))
        runCurrent()

        assertEquals(listOf<String?>(null, "UA", null), repository.topPlayersCountries)
        assertEquals(TopPlayers.Loaded(fake.remoteTop(null)), viewModel.uiState.value.topPlayers)
        assertEquals(false, preferences.leaderboardCountry.first())
    }

    @Test
    fun `saved country choice is restored with a single request`() = runTest {
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(RankingScope.Country, state.rankingScope)
        assertEquals("UA", state.myCountry)
        assertEquals(listOf<String?>("UA"), repository.topPlayersCountries)
    }

    @Test
    fun `saved country choice without my profile falls back to the global list`() = runTest {
        preferences.setLeaderboardCountry(true)
        val viewModel = createLeaderboard()
        runCurrent()

        assertNull(viewModel.uiState.value.myCountry)
        assertEquals(listOf<String?>(null), repository.topPlayersCountries)
    }

    @Test
    fun `saved country choice does not claim the global ranking while my country loads`() = runTest {
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val gate = CompletableDeferred<Unit>()
        repository.refreshGate = gate
        val viewModel = createLeaderboard()
        runCurrent()

        val pending = viewModel.uiState.value
        assertTrue(pending.rankingPending)
        assertEquals(TopPlayers.Loading, pending.topPlayers)
        assertEquals(emptyList<String?>(), repository.topPlayersCountries)

        gate.complete(Unit)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(false, state.rankingPending)
        assertEquals(RankingScope.Country, state.rankingScope)
        assertEquals("UA", state.myCountry)
        assertEquals(listOf<String?>("UA"), repository.topPlayersCountries)
    }

    @Test
    fun `leaderboard is pending until the saved scope is read`() = runTest {
        val viewModel = createLeaderboard()

        assertTrue(viewModel.uiState.value.rankingPending)
        runCurrent()
        assertEquals(false, viewModel.uiState.value.rankingPending)
    }

    @Test
    fun `unresolvable country falls back to a consistent global state`() = runTest {
        preferences.setLeaderboardCountry(true)
        fake.setRemotePlayer(SampleData.alice.copy(country = ""))
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(false, state.rankingPending)
        assertNull(state.myCountry)
        assertEquals(false, state.countryRanking)
        assertEquals(listOf<String?>(null), repository.topPlayersCountries)
        assertEquals(TopPlayers.Loaded(fake.remoteTop(null)), state.topPlayers)
    }

    @Test
    fun `unpinning my profile in country mode goes back to the global list`() = runTest {
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        myProfile.setMyPlayerId(null)
        runCurrent()

        assertNull(viewModel.uiState.value.myCountry)
        assertEquals(listOf<String?>("UA", null), repository.topPlayersCountries)
    }

    @Test
    fun `searching in country mode still searches everyone and keeps the ranking`() = runTest {
        fake.setRemotePlayer(frenchman)
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()
        val countryTop = viewModel.uiState.value.topPlayers

        viewModel.onEvent(SearchEvent.QueryChanged("pierre"))
        advance(SearchViewModel.DebounceMillis)

        assertEquals(SearchResults.Loaded(listOf(frenchman)), viewModel.uiState.value.results)
        assertEquals(countryTop, viewModel.uiState.value.topPlayers)
        assertEquals(listOf<String?>("UA"), repository.topPlayersCountries)
    }

    @Test
    fun `retry after a failure asks for the same country`() = runTest {
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()
        fake.error = DataError.Network
        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Global))
        runCurrent()
        assertTrue(viewModel.uiState.value.topPlayers is TopPlayers.Failed)

        fake.error = null
        viewModel.onEvent(SearchEvent.RetrySuggestions)
        runCurrent()

        assertEquals(listOf<String?>("UA", null, null), repository.topPlayersCountries)
        assertTrue(viewModel.uiState.value.topPlayers is TopPlayers.Loaded)
    }

    @Test
    fun `retry resolves my country again after the profile failed to load`() = runTest {
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        fake.error = DataError.Network
        val viewModel = createLeaderboard()
        runCurrent()
        assertNull(viewModel.uiState.value.myCountry)
        assertTrue(viewModel.uiState.value.topPlayers is TopPlayers.Failed)

        fake.error = null
        viewModel.onEvent(SearchEvent.RetrySuggestions)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals("UA", state.myCountry)
        assertTrue(state.countryRanking)
        assertEquals("UA", repository.topPlayersCountries.last())
        assertEquals(TopPlayers.Loaded(fake.remoteTop("UA")), state.topPlayers)
    }

    @Test
    fun `quick switch from the country to global shows only the global result`() = runTest {
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()
        repository.topPlayersDelayMillis = { country -> if (country == null) 0 else 1_000 }

        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Country))
        runCurrent()
        viewModel.onEvent(SearchEvent.RankingScopeSelected(RankingScope.Global))
        advance(1_000)

        assertEquals(listOf<String?>(null, "UA", null), repository.topPlayersCountries)
        assertEquals(listOf<String?>("UA"), repository.cancelledTopPlayers)
        assertEquals(TopPlayers.Loaded(fake.remoteTop(null)), viewModel.uiState.value.topPlayers)
    }

    @Test
    fun `pinning a profile from another country reloads the list for that country`() = runTest {
        fake.setRemotePlayer(frenchman)
        preferences.setLeaderboardCountry(true)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createLeaderboard()
        runCurrent()

        myProfile.setMyPlayerId(frenchman.id)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals("FR", state.myCountry)
        assertEquals(listOf<String?>("UA", "FR"), repository.topPlayersCountries)
        assertEquals(TopPlayers.Loaded(fake.remoteTop("FR")), state.topPlayers)
    }

    @Test
    fun `picker with following ignores the country switch`() = runTest {
        myProfile.setMyPlayerId(SampleData.alice.id)
        preferences.setLeaderboardCountry(true)
        val viewModel = createViewModel()
        runCurrent()

        assertNull(viewModel.uiState.value.myCountry)
        assertEquals(listOf<String?>(null), repository.topPlayersCountries)
    }

    private suspend fun FakePlayerRepository.remoteTop(country: String?): List<Player> =
        (topPlayers(country) as DataResult.Success).data.players

    // endregion
}

/** Запоминает запросы и умеет задерживать ответ, остальное делегирует [delegate]. */
private class RecordingPlayerRepository(
    private val delegate: PlayerRepository,
) : PlayerRepository by delegate {
    val queries = mutableListOf<String>()
    val followingRequests = mutableListOf<String>()
    var topPlayersRequests = 0
    val topPlayersCountries = mutableListOf<String?>()
    var refreshGate: CompletableDeferred<Unit>? = null
    var searchDelayMillis: (query: String) -> Long = { 0 }

    /** Сколько виртуальных миллисекунд ответ рейтинга для страны висит до выдачи. */
    var topPlayersDelayMillis: (country: String?) -> Long = { 0 }

    /** Страны, запрос рейтинга которых отменили, не дождавшись ответа. */
    val cancelledTopPlayers = mutableListOf<String?>()

    override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> {
        refreshGate?.await()
        return delegate.refreshPlayer(id, force)
    }

    override suspend fun search(query: String): DataResult<List<Player>> {
        queries += query
        delay(searchDelayMillis(query))
        return delegate.search(query)
    }

    override suspend fun following(playerId: String): DataResult<List<FollowedPlayer>> {
        followingRequests += playerId
        return delegate.following(playerId)
    }

    override suspend fun topPlayers(country: String?, page: Int): DataResult<PlayerRankingPage> {
        topPlayersRequests++
        topPlayersCountries += country
        try {
            delay(topPlayersDelayMillis(country))
        } catch (e: CancellationException) {
            cancelledTopPlayers += country
            throw e
        }
        return delegate.topPlayers(country, page)
    }
}
