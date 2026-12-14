package io.github.nahaichukplaton.blstats.feature.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val repository = FakePlayerRepository()
    private val myProfileRepository = FakeMyProfileRepository()
    private val awardsRepository = FakePlayerAwardsRepository()
    private val alice = SampleData.alice

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(playerId: String = alice.id) =
        ProfileViewModel(
            SavedStateHandle(mapOf(ProfileDestination.ARG_PLAYER_ID to playerId)),
            repository,
            myProfileRepository,
            awardsRepository,
        )

    /** Пропускает промежуточные состояния, пока идёт обновление. */
    private suspend fun ReceiveTurbine<ProfileUiState>.awaitIdle(): ProfileUiState {
        var state = awaitItem()
        while (state.isRefreshing) state = awaitItem()
        return state
    }

    @Test
    fun `starts with loading for the requested player`() = runTest {
        viewModel().uiState.test {
            val initial = awaitItem()

            assertEquals(alice.id, initial.playerId)
            assertEquals(ProfileScreenKind.Loading, initial.kind)
            assertTrue(initial.isRefreshing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `opening loads the player and the rank history`() = runTest {
        viewModel().uiState.test {
            val state = awaitIdle()

            assertEquals(ProfileScreenKind.Content, state.kind)
            assertEquals(alice, state.player)
            assertEquals(SampleData.rankHistory(alice.id).sortedBy { it.timestamp }, state.history)
            assertNull(state.error)
            assertFalse(state.showsCachedData)
        }
    }

    @Test
    fun `network error without cached data shows the error screen`() = runTest {
        repository.error = DataError.Network

        viewModel().uiState.test {
            val state = awaitIdle()

            assertEquals(ProfileScreenKind.Error, state.kind)
            assertEquals(DataError.Network, state.error)
            assertNull(state.player)
        }
    }

    @Test
    fun `unknown player shows the not found screen`() = runTest {
        viewModel(playerId = "no-such-id").uiState.test {
            val state = awaitIdle()

            assertEquals(ProfileScreenKind.NotFound, state.kind)
            assertEquals(DataError.NotFound, state.error)
        }
    }

    @Test
    fun `failed refresh keeps cached data and marks it as cached`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitIdle()
            repository.error = DataError.Network

            viewModel.onEvent(ProfileEvent.Refresh)
            assertTrue(awaitItem().isRefreshing)
            val state = awaitIdle()

            assertEquals(ProfileScreenKind.Content, state.kind)
            assertEquals(alice, state.player)
            assertEquals(DataError.Network, state.error)
            assertTrue(state.showsCachedData)
        }
    }

    @Test
    fun `successful refresh after an error clears the error and updates the player`() = runTest {
        repository.error = DataError.RateLimited()
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertTrue(awaitIdle().error is DataError.RateLimited)
            repository.error = null
            val updated = alice.copy(pp = alice.pp + 50, rank = alice.rank - 5)
            repository.setRemotePlayer(updated)

            viewModel.onEvent(ProfileEvent.Refresh)
            var state = awaitIdle()
            // Профиль и история приходят из базы отдельными событиями.
            while (state.player != updated || state.history.isEmpty()) state = awaitItem()

            assertEquals(ProfileScreenKind.Content, state.kind)
            assertNull(state.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `chart mode changes on request`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(ChartMode.Rank, awaitIdle().chartMode)

            viewModel.onEvent(ProfileEvent.ChartModeSelected(ChartMode.Pp))

            assertEquals(ChartMode.Pp, awaitItem().chartMode)
        }
    }

    @Test
    fun `profile is not marked as mine when nothing is pinned`() = runTest {
        viewModel().uiState.test {
            assertFalse(awaitIdle().isMyProfile)
        }
    }

    @Test
    fun `pinned player is marked as my profile`() = runTest {
        myProfileRepository.setMyPlayerId(alice.id)

        viewModel().uiState.test {
            assertTrue(awaitIdle().isMyProfile)
        }
    }

    @Test
    fun `another pinned player does not mark this profile as mine`() = runTest {
        myProfileRepository.setMyPlayerId(SampleData.bob.id)

        viewModel().uiState.test {
            assertFalse(awaitIdle().isMyProfile)
        }
    }

    @Test
    fun `toggling pins the profile and toggling again unpins it`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitIdle()

            viewModel.onEvent(ProfileEvent.ToggleMyProfile)
            assertTrue(awaitItem().isMyProfile)
            assertEquals(alice.id, myProfileRepository.myPlayerId.first())

            viewModel.onEvent(ProfileEvent.ToggleMyProfile)
            assertFalse(awaitItem().isMyProfile)
            assertNull(myProfileRepository.myPlayerId.first())
        }
    }

    @Test
    fun `pinning replaces the previously pinned player`() = runTest {
        myProfileRepository.setMyPlayerId(SampleData.bob.id)
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitIdle()

            viewModel.onEvent(ProfileEvent.ToggleMyProfile)

            assertTrue(awaitItem().isMyProfile)
            assertEquals(alice.id, myProfileRepository.myPlayerId.first())
        }
    }

    private val badge = Badge(1, "Winner", "https://cdn/b.png", "https://beatleader.com/e", Instant.EPOCH)
    private val achievement = Achievement(2, "Ranked Week", "Play ranked", null, 1, 3, "Rookie", Instant.EPOCH)

    @Test
    fun `awards from the cache are in the state and the card is shown`() = runTest {
        awardsRepository.setCached(alice.id, PlayerAwards(listOf(badge), listOf(achievement)))

        viewModel().uiState.test {
            var state = awaitIdle()
            while (!state.showsAwards) state = awaitItem()

            assertEquals(listOf(badge), state.awards.badges)
            assertEquals(listOf(achievement), state.awards.achievements)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `awards are refreshed and observed under the same id`() = runTest {
        awardsRepository.remote = PlayerAwards(listOf(badge), emptyList())

        viewModel().uiState.test {
            var state = awaitIdle()
            while (!state.showsAwards) state = awaitItem()

            assertEquals(listOf(alice.id), awardsRepository.refreshedIds)
            assertEquals(setOf(alice.id), awardsRepository.observedIds.toSet())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `awards are refreshed again on pull to refresh`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitIdle()
            viewModel.onEvent(ProfileEvent.Refresh)
            testScheduler.advanceUntilIdle()

            assertEquals(listOf(alice.id, alice.id), awardsRepository.refreshedIds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `no awards hide the card`() = runTest {
        viewModel().uiState.test {
            val state = awaitIdle()

            assertFalse(state.showsAwards)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `failed awards refresh is silent and keeps cached awards`() = runTest {
        awardsRepository.setCached(alice.id, PlayerAwards(listOf(badge), emptyList()))
        awardsRepository.error = DataError.Network

        viewModel().uiState.test {
            var state = awaitIdle()
            while (!state.showsAwards) state = awaitItem()
            testScheduler.advanceUntilIdle()

            assertNull(state.error)
            assertEquals(listOf(badge), state.awards.badges)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `hanging awards refresh does not hold the profile refresh`() = runTest {
        awardsRepository.hangs = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            val state = awaitIdle()

            assertFalse(state.isRefreshing)
            cancelAndIgnoreRemainingEvents()
        }
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `new refresh cancels the stuck awards refresh`() = runTest {
        awardsRepository.setCached(alice.id, PlayerAwards(listOf(badge), listOf(achievement)))
        awardsRepository.hangs = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitIdle()
            testScheduler.runCurrent()
            assertEquals(0, awardsRepository.cancelledRefreshes)

            viewModel.onEvent(ProfileEvent.Refresh)
            val state = awaitIdle()
            testScheduler.runCurrent()

            assertEquals(1, awardsRepository.cancelledRefreshes)
            assertEquals(2, awardsRepository.refreshedIds.size)
            assertEquals(listOf(badge), state.awards.badges)
            assertEquals(listOf(achievement), state.awards.achievements)
            cancelAndIgnoreRemainingEvents()
        }
        viewModel.viewModelScope.cancel()
    }
}
