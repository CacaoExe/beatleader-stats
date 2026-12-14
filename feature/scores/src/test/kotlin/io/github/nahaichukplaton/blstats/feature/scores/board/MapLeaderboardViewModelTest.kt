package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.lifecycle.SavedStateHandle
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.scores.navigation.MapLeaderboardDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class MapLeaderboardViewModelTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob.copy(country = "FR")
    private val carol = alice.copy(id = "3", name = "Carol", country = "UA")

    private val myScore: Score = SampleData.scores.first()
    private val board = MapLeaderboard(
        id = "demo1",
        map = myScore.map,
        difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
        totalPlays = 3,
    )

    private fun entry(rank: Int, player: Player) = LeaderboardEntry(
        scoreId = rank.toLong(),
        rank = rank,
        player = player,
        accuracy = 0.9,
        pp = 100.0,
        fullCombo = true,
        missedNotes = 0,
        badCuts = 0,
        postedAt = Instant.EPOCH,
    )

    private val entries = listOf(entry(1, bob), entry(2, alice), entry(3, carol))

    private val myScoreOnBoard = myScore.copy(leaderboardId = board.id, difficulty = board.difficulty)

    private lateinit var leaderboards: FakeMapLeaderboardRepository
    private lateinit var players: FakePlayerRepository

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        myId: String? = alice.id,
        scores: List<Score> = listOf(myScoreOnBoard),
        player: Player = alice,
    ): MapLeaderboardViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        leaderboards = FakeMapLeaderboardRepository(board, entries)
        players = FakePlayerRepository(remotePlayers = listOf(player, bob))
        return MapLeaderboardViewModel(
            SavedStateHandle(mapOf(MapLeaderboardDestination.ARG_LEADERBOARD_ID to board.id)),
            leaderboards,
            FakeScoreRepository(scores = scores),
            players,
            FakeMyProfileRepository(myId),
        )
    }

    private fun TestScope.loaded(
        myId: String? = alice.id,
        scores: List<Score> = listOf(myScoreOnBoard),
        player: Player = alice,
    ) = viewModel(myId, scores, player).also { advanceUntilIdle() }

    @Test
    fun `starts loading`() = runTest {
        assertEquals(LeaderboardHeader.Loading, viewModel().uiState.value.header)
    }

    @Test
    fun `loads the map header and the entries`() = runTest {
        val viewModel = loaded()
        collectEntries(viewModel)
        advanceUntilIdle()

        assertEquals(LeaderboardHeader.Loaded(board), viewModel.uiState.value.header)
        assertEquals(listOf<String?>(null), leaderboards.entryRequests)
    }

    @Test
    fun `without my profile there is no country switch and no place`() = runTest {
        val viewModel = loaded(myId = null)

        val state = viewModel.uiState.value
        assertNull(state.myPlayerId)
        assertNull(state.country)
        assertFalse(state.showsScopeSwitch)
        assertNull(state.yourPlace)
    }

    @Test
    fun `my profile with a country shows the switch on global`() = runTest {
        val state = loaded().uiState.value

        assertEquals("UA", state.country)
        assertTrue(state.showsScopeSwitch)
        assertEquals(LeaderboardScope.Global, state.scope)
    }

    @Test
    fun `a profile without a valid country hides the switch`() = runTest {
        val state = loaded(player = alice.copy(country = "not set")).uiState.value

        assertNull(state.country)
        assertFalse(state.showsScopeSwitch)
    }

    @Test
    fun `country scope asks for my country entries and its play count`() = runTest {
        val viewModel = loaded()
        collectEntries(viewModel)
        advanceUntilIdle()

        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country))
        advanceUntilIdle()

        assertEquals("UA", leaderboards.entryRequests.last())
        assertEquals(2, (viewModel.uiState.value.header as LeaderboardHeader.Loaded).leaderboard.totalPlays)
        assertEquals("UA", (viewModel.uiState.value.header as LeaderboardHeader.Loaded).country)

        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Global))
        advanceUntilIdle()

        assertEquals(listOf<String?>(null, "UA", null), leaderboards.entryRequests)
        assertEquals(3, (viewModel.uiState.value.header as LeaderboardHeader.Loaded).leaderboard.totalPlays)
    }

    @Test
    fun `your place is my score on this map`() = runTest {
        assertEquals(myScoreOnBoard, loaded().uiState.value.yourPlace)
    }

    @Test
    fun `your place is absent when I have not played the map`() = runTest {
        assertNull(loaded(scores = emptyList()).uiState.value.yourPlace)
    }

    @Test
    fun `unpinning my profile hides the place and returns to global`() = runTest {
        val myProfile = FakeMyProfileRepository(alice.id)
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        leaderboards = FakeMapLeaderboardRepository(board, entries)
        val viewModel = MapLeaderboardViewModel(
            SavedStateHandle(mapOf(MapLeaderboardDestination.ARG_LEADERBOARD_ID to board.id)),
            leaderboards,
            FakeScoreRepository(scores = listOf(myScoreOnBoard)),
            FakePlayerRepository(remotePlayers = listOf(alice)),
            myProfile,
        )
        advanceUntilIdle()
        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country))
        advanceUntilIdle()

        myProfile.setMyPlayerId(null)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(LeaderboardScope.Global, state.scope)
        assertNull(state.yourPlace)
        assertFalse(state.showsScopeSwitch)
    }

    @Test
    fun `header error is shown and retry loads it`() = runTest {
        val viewModel = viewModel()
        leaderboards.error = DataError.Network
        advanceUntilIdle()

        assertEquals(LeaderboardHeader.Failed(DataError.Network), viewModel.uiState.value.header)
        assertNull(viewModel.uiState.value.yourPlace)

        leaderboards.error = null
        viewModel.onEvent(MapLeaderboardEvent.Retry)
        advanceUntilIdle()

        assertEquals(LeaderboardHeader.Loaded(board), viewModel.uiState.value.header)
        assertEquals(myScoreOnBoard, viewModel.uiState.value.yourPlace)
    }

    @Test
    fun `header follows my country when it changes while country is selected`() = runTest {
        val viewModel = loaded()
        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country))
        advanceUntilIdle()

        players.setRemotePlayer(alice.copy(country = "FR"))
        players.refreshPlayer(alice.id, force = true)
        advanceUntilIdle()

        val header = viewModel.uiState.value.header as LeaderboardHeader.Loaded
        assertEquals("FR", header.country)
        assertEquals(1, header.leaderboard.totalPlays)
    }

    @Test
    fun `header returns to the global count when my country disappears`() = runTest {
        val viewModel = loaded()
        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country))
        advanceUntilIdle()

        players.setRemotePlayer(alice.copy(country = "not set"))
        players.refreshPlayer(alice.id, force = true)
        advanceUntilIdle()

        val header = viewModel.uiState.value.header as LeaderboardHeader.Loaded
        assertNull(header.country)
        assertEquals(3, header.leaderboard.totalPlays)
    }

    @Test
    fun `a failed country header does not pass the global count off as the country one`() = runTest {
        val viewModel = loaded()
        leaderboards.error = DataError.Network

        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        val header = state.header as LeaderboardHeader.Loaded
        assertEquals(LeaderboardScope.Country, state.scope)
        assertEquals(board.map, header.leaderboard.map)
        assertNull(header.playsFor(state.activeCountry))
        assertEquals(3, header.playsFor(null))
    }

    @Test
    fun `entries deliver the items and deliver them again after the scope switches back`() = runTest {
        val viewModel = loaded()
        collectEntries(viewModel)
        advanceUntilIdle()

        assertEquals(entries, viewModel.entries.asSnapshot())

        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country))
        advanceUntilIdle()
        assertEquals(listOf(entries[1], entries[2]), viewModel.entries.asSnapshot())

        viewModel.onEvent(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Global))
        advanceUntilIdle()
        assertEquals(entries, viewModel.entries.asSnapshot())
    }

    @Test
    fun `retry after a header error keeps your place`() = runTest {
        val viewModel = loaded()
        leaderboards.error = DataError.Network

        viewModel.onEvent(MapLeaderboardEvent.Retry)
        advanceUntilIdle()
        assertEquals(LeaderboardHeader.Failed(DataError.Network), viewModel.uiState.value.header)
        assertEquals(myScoreOnBoard, viewModel.uiState.value.yourPlace)

        leaderboards.error = null
        viewModel.onEvent(MapLeaderboardEvent.Retry)
        advanceUntilIdle()
        assertEquals(LeaderboardHeader.Loaded(board), viewModel.uiState.value.header)
        assertEquals(myScoreOnBoard, viewModel.uiState.value.yourPlace)
    }

    /** `cachedIn` стартует с первым подписчиком, поэтому список читаем в фоне, как это делает экран. */
    private fun TestScope.collectEntries(viewModel: MapLeaderboardViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.entries.collect {} }
    }
}
