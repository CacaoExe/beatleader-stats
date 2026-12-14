package io.github.nahaichukplaton.blstats.feature.search.follows

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FollowsViewModelTest {
    private val repository = FakePlayerRepository()
    private val myProfile = FakeMyProfileRepository()

    private val opponent = FollowedPlayer(id = "76561190000000010", name = "Opponent", avatarUrl = null, mutual = true)
    private val golova = FollowedPlayer(id = "76561190000000011", name = "NSGolova", avatarUrl = null, mutual = false)
    private val fan = FollowedPlayer(id = "76561190000000012", name = "Fan", avatarUrl = null, mutual = false)

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.createViewModel(): FollowsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return FollowsViewModel(repository, myProfile)
    }

    @Test
    fun `without a pinned profile both lists say so and nothing is requested`() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(FollowsList.NoProfile, state.following)
        assertEquals(FollowsList.NoProfile, state.followers)
        assertEquals(emptyList<String>(), repository.followingRequests)
        assertEquals(emptyList<String>(), repository.followersRequests)
    }

    @Test
    fun `following of the pinned profile is loaded on start and followers wait for their tab`() = runTest {
        repository.remoteFollowing[SampleData.alice.id] = listOf(opponent, golova)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(FollowsList.Loaded(listOf(opponent, golova)), state.following)
        assertEquals(FollowsList.Loading, state.followers)
        assertEquals(emptyList<String>(), repository.followersRequests)
    }

    @Test
    fun `switching to followers loads them once`() = runTest {
        repository.remoteFollowers[SampleData.alice.id] = listOf(fan)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()

        viewModel.onEvent(FollowsEvent.TabSelected(FollowsTab.Followers))
        runCurrent()
        viewModel.onEvent(FollowsEvent.TabSelected(FollowsTab.Following))
        runCurrent()
        viewModel.onEvent(FollowsEvent.TabSelected(FollowsTab.Followers))
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(1, repository.followersRequests.size)
        assertEquals(FollowsTab.Followers, state.tab)
        assertEquals(FollowsList.Loaded(listOf(fan)), state.visible)
    }

    @Test
    fun `failed list is shown and retry reloads only the visible one`() = runTest {
        repository.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        myProfile.setMyPlayerId(SampleData.alice.id)
        repository.error = DataError.Network
        val viewModel = createViewModel()
        runCurrent()
        assertEquals(FollowsList.Failed(DataError.Network), viewModel.uiState.value.following)

        repository.error = null
        viewModel.onEvent(FollowsEvent.Retry)
        runCurrent()

        assertEquals(FollowsList.Loaded(listOf(opponent)), viewModel.uiState.value.following)
        assertEquals(emptyList<String>(), repository.followersRequests)
    }

    @Test
    fun `pinning another profile resets both lists`() = runTest {
        repository.remoteFollowing[SampleData.alice.id] = listOf(opponent)
        repository.remoteFollowing[SampleData.bob.id] = listOf(golova)
        myProfile.setMyPlayerId(SampleData.alice.id)
        val viewModel = createViewModel()
        runCurrent()
        assertEquals(FollowsList.Loaded(listOf(opponent)), viewModel.uiState.value.following)

        myProfile.setMyPlayerId(SampleData.bob.id)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(FollowsList.Loaded(listOf(golova)), state.following)
        assertEquals(FollowsList.Loading, state.followers)
        assertEquals(SampleData.bob.id, repository.followingRequests.last())
    }
}
