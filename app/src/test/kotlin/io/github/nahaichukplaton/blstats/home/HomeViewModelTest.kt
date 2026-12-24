package io.github.nahaichukplaton.blstats.home

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val aliceAndBob = PinnedComparison(alice.id, bob.id)
    private val label = PinnedComparisonLabel(alice.name, bob.name)

    private fun pinnedProfile() = FakeMyProfileRepository(alice.id)

    private fun viewModel(profile: MyProfileRepository) =
        HomeViewModel(FakePinnedComparisonRepository(), FakePlayerRepository(), profile)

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
        val viewModel = HomeViewModel(FakePinnedComparisonRepository(), FakePlayerRepository(), pinnedProfile())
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
        val viewModel = HomeViewModel(FakePinnedComparisonRepository(aliceAndBob), players, pinnedProfile())
        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            assertEquals(HomeUiState(label), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `label is hidden while a name is unknown`() = runTest {
        val players = FakePlayerRepository()
        val viewModel = HomeViewModel(FakePinnedComparisonRepository(aliceAndBob), players, pinnedProfile())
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
        val viewModel = HomeViewModel(pinned, players, pinnedProfile())
        viewModel.uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            assertEquals(HomeUiState(label), awaitItem())
            pinned.unpin()
            assertEquals(HomeUiState(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `without a pinned profile the hint to find it is shown`() = runTest {
        viewModel(FakeMyProfileRepository()).uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            assertEquals(HomeUiState(showFindProfile = true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the hint is not shown until the pinned profile is read`() = runTest {
        val stored = MutableSharedFlow<String?>()
        val profile = object : MyProfileRepository {
            override val myPlayerId: Flow<String?> = stored

            override suspend fun setMyPlayerId(playerId: String?) = Unit
        }
        viewModel(profile).uiState.test {
            assertEquals(HomeUiState(), awaitItem())
            runCurrent()
            expectNoEvents()
            stored.emit(null)
            assertEquals(HomeUiState(showFindProfile = true), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the hint never flashes when a profile is pinned`() = runTest {
        val viewModel = viewModel(pinnedProfile())
        val states = mutableListOf<HomeUiState>()
        backgroundScope.launch { viewModel.uiState.toList(states) }
        runCurrent()
        assertTrue(states.isNotEmpty())
        assertTrue(states.none { it.showFindProfile })
    }

    /** «Find a player» → профиль → закрепить → «Назад»: это дольше 5 секунд, а «Главная» всё это время не видна. */
    @Test
    fun `a profile pinned while home is hidden removes the hint before home is shown again`() = runTest {
        val profile = FakeMyProfileRepository()
        val viewModel = viewModel(profile)
        val home = launch { viewModel.uiState.collect {} }
        runCurrent()
        assertTrue(viewModel.uiState.value.showFindProfile)

        home.cancel()
        advanceTimeBy(HiddenMillis)
        profile.setMyPlayerId(alice.id)
        runCurrent()

        assertFalse(viewModel.uiState.value.showFindProfile)
    }

    private companion object {
        const val HiddenMillis = 60_000L
    }
}
