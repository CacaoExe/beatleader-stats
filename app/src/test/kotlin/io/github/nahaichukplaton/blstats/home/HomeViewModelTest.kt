package io.github.nahaichukplaton.blstats.home

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val aliceAndBob = PinnedComparison(alice.id, bob.id)
    private val label = PinnedComparisonLabel(alice.name, bob.name)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `no pinned comparison gives no label`() = runTest {
        val viewModel = HomeViewModel(FakePinnedComparisonRepository(), FakePlayerRepository())
        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `pinned comparison gives both names once the players are cached`() = runTest {
        val players = FakePlayerRepository()
        players.refreshPlayer(alice.id)
        players.refreshPlayer(bob.id)
        val viewModel = HomeViewModel(FakePinnedComparisonRepository(aliceAndBob), players)
        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            assertEquals(HomeUiState(label), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `label is hidden while a name is unknown`() = runTest {
        val players = FakePlayerRepository()
        val viewModel = HomeViewModel(FakePinnedComparisonRepository(aliceAndBob), players)
        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            expectNoEvents()
            players.refreshPlayer(alice.id)
            players.refreshPlayer(bob.id)
            assertEquals(HomeUiState(label), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `unpinning removes the label`() = runTest {
        val players = FakePlayerRepository()
        players.refreshPlayer(alice.id)
        players.refreshPlayer(bob.id)
        val pinned = FakePinnedComparisonRepository(aliceAndBob)
        val viewModel = HomeViewModel(pinned, players)
        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            assertEquals(HomeUiState(label), awaitItem())
            pinned.unpin()
            assertEquals(HomeUiState(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
