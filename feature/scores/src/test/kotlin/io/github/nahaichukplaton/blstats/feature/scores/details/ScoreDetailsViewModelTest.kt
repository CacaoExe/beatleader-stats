package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScoreDetailsViewModelTest {
    private val score = SampleData.scores.first()
    private val stats = checkNotNull(SampleData.scoreStats(score.id))
    private val player = checkNotNull(SampleData.players.firstOrNull { it.id == score.playerId })

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        repository: FakeScoreRepository = FakeScoreRepository(),
        players: PlayerRepository = FakePlayerRepository(),
        scoreId: Long = score.id,
    ): ScoreDetailsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return ScoreDetailsViewModel(
            SavedStateHandle(mapOf(ScoreDetailsDestination.ARG_SCORE_ID to scoreId)),
            repository,
            players,
        )
    }

    private fun TestScope.loadedViewModel(): ScoreDetailsViewModel = viewModel().also { advanceUntilIdle() }

    @Test
    fun `starts loading`() = runTest {
        val viewModel = viewModel()

        assertEquals(
            ScoreDetailsUiState(score = ScoreState.Loading, stats = StatsState.Loading),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `loads the score and its stats`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(
            ScoreDetailsUiState(
                score = ScoreState.Loaded(score),
                stats = StatsState.Loaded(stats),
                player = PlayerState.Loaded(player),
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `unknown score id gives not found`() = runTest {
        val viewModel = viewModel(scoreId = 404L)
        advanceUntilIdle()

        assertEquals(ScoreState.Failed(DataError.NotFound), viewModel.uiState.value.score)
    }

    @Test
    fun `score without stats is still shown`() = runTest {
        val viewModel = viewModel(repository = FakeScoreRepository(scoreStats = { null }))
        advanceUntilIdle()

        assertEquals(
            ScoreDetailsUiState(
                score = ScoreState.Loaded(score),
                stats = StatsState.Unavailable,
                player = PlayerState.Loaded(player),
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `network failure is shown and retry loads everything`() = runTest {
        val repository = FakeScoreRepository().apply { error = DataError.Network }
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        assertEquals(ScoreState.Failed(DataError.Network), viewModel.uiState.value.score)

        repository.error = null
        viewModel.onEvent(ScoreDetailsEvent.Retry)

        assertEquals(ScoreState.Loading, viewModel.uiState.value.score)

        advanceUntilIdle()

        assertEquals(
            ScoreDetailsUiState(
                score = ScoreState.Loaded(score),
                stats = StatsState.Loaded(stats),
                player = PlayerState.Loaded(player),
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `opening a highlight is left to navigation`() = runTest {
        val viewModel = loadedViewModel()
        val before = viewModel.uiState.value

        viewModel.onEvent(ScoreDetailsEvent.OpenHighlight(score.id, score.map.hash))
        advanceUntilIdle()

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `score is shown without the player when the profile does not load`() = runTest {
        val viewModel = viewModel(players = FakePlayerRepository().apply { error = DataError.Network })
        advanceUntilIdle()

        assertEquals(ScoreState.Loaded(score), viewModel.uiState.value.score)
        assertEquals(PlayerState.Unavailable, viewModel.uiState.value.player)
    }

    @Test
    fun `share, player and map leaderboard are left to the screen and navigation`() = runTest {
        val viewModel = loadedViewModel()
        val before = viewModel.uiState.value

        viewModel.onEvent(ScoreDetailsEvent.OpenMapLeaderboard(score.leaderboardId))
        viewModel.onEvent(ScoreDetailsEvent.Share("text"))
        viewModel.onEvent(ScoreDetailsEvent.OpenPlayer(score.playerId))
        advanceUntilIdle()

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `player comes from the cache before the network returns`() = runTest {
        val cached = FakePlayerRepository()
        cached.refreshPlayer(score.playerId, force = false)
        val offline = object : PlayerRepository by cached {
            override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> = awaitCancellation()
        }

        val viewModel = viewModel(players = offline)
        advanceUntilIdle()

        assertEquals(PlayerState.Loaded(player), viewModel.uiState.value.player)
    }

    @Test
    fun `player is loading until the network answers when nothing is cached`() = runTest {
        val pending = object : PlayerRepository by FakePlayerRepository() {
            override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> = awaitCancellation()
        }

        val viewModel = viewModel(players = pending)
        advanceUntilIdle()

        assertEquals(ScoreState.Loaded(score), viewModel.uiState.value.score)
        assertEquals(PlayerState.Loading, viewModel.uiState.value.player)
    }

    @Test
    fun `player that appears in the database after an error is shown`() = runTest {
        val players = FakePlayerRepository().apply { error = DataError.Network }
        val viewModel = viewModel(players = players)
        advanceUntilIdle()
        assertEquals(PlayerState.Unavailable, viewModel.uiState.value.player)

        // Как если бы пользователь открыл профиль, тот загрузился, и он вернулся на скор.
        players.error = null
        players.refreshPlayer(score.playerId)
        advanceUntilIdle()

        assertEquals(PlayerState.Loaded(player), viewModel.uiState.value.player)
    }

    @Test
    fun `retry replaces the observation of the player`() = runTest {
        val cache = MutableStateFlow<Player?>(player)
        val players = object : PlayerRepository by FakePlayerRepository() {
            override fun observePlayer(id: String): Flow<Player?> = cache
        }
        val viewModel = viewModel(players = players)
        advanceUntilIdle()
        assertEquals(1, cache.subscriptionCount.value)

        viewModel.onEvent(ScoreDetailsEvent.Retry)
        advanceUntilIdle()

        assertEquals(1, cache.subscriptionCount.value)
        assertEquals(PlayerState.Loaded(player), viewModel.uiState.value.player)
    }

    @Test
    fun `cached player stays when the refresh fails`() = runTest {
        val cached = FakePlayerRepository()
        cached.refreshPlayer(score.playerId, force = false)
        val offline = object : PlayerRepository by cached {
            override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> =
                DataResult.Failure(DataError.Network)
        }

        val viewModel = viewModel(players = offline)
        advanceUntilIdle()

        assertEquals(PlayerState.Loaded(player), viewModel.uiState.value.player)
    }
}
