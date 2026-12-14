package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeFollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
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

@OptIn(ExperimentalCoroutinesApi::class)
class FollowedActivityViewModelTest {
    private val repository = FakeFollowedActivityRepository()
    private val myProfile = FakeMyProfileRepository()
    private val owner = SampleData.alice.id
    private val friend = FollowedPlayer(id = SampleData.bob.id, name = "Bob", avatarUrl = null, mutual = true)
    private val feed = SampleData.scores.map { FollowedScore(it, friend) }
    private val scoresProgress = MutableSharedFlow<FollowedLoadProgress>(extraBufferCapacity = 16)
    private val rankingProgress = MutableSharedFlow<FollowedLoadProgress>(extraBufferCapacity = 16)

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun TestScope.createViewModel(pinned: Boolean = true): FollowedActivityViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        repository.scoresRefresh = { scoresProgress }
        repository.rankingRefresh = { rankingProgress }
        if (pinned) myProfile.setMyPlayerId(owner)
        return FollowedActivityViewModel(repository, myProfile).also { runCurrent() }
    }

    @Test
    fun `without a pinned profile nothing is requested`() = runTest {
        val viewModel = createViewModel(pinned = false)

        assertEquals(FollowedOwner.NotPinned, viewModel.uiState.value.owner)
        assertTrue(repository.scoresRefreshRequests.isEmpty())
    }

    @Test
    fun `scores refresh starts on open and ranking refresh waits for its tab`() = runTest {
        val viewModel = createViewModel()

        assertEquals(listOf(owner), repository.scoresRefreshRequests)
        assertTrue(repository.rankingRefreshRequests.isEmpty())
        assertEquals(FollowedActivityTab.Scores, viewModel.uiState.value.tab)

        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking))
        runCurrent()
        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Scores))
        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking))
        runCurrent()

        assertEquals(listOf(owner), repository.rankingRefreshRequests)
    }

    @Test
    fun `fresh cached scores are shown at once without a refresh or a progress bar`() = runTest {
        repository.setScores(owner, feed)
        repository.freshScores += owner

        val viewModel = createViewModel()

        assertTrue(repository.scoresRefreshRequests.isEmpty())
        val scores = viewModel.uiState.value.scores
        assertEquals(feed, scores.items)
        assertEquals(feed.map { it.listKey() }.toSet(), scores.cachedKeys)
        assertFalse(scores.isLoading)
        assertFalse(scores.showsProgress)
        assertTrue(scores.hasRefreshed)
        assertEquals(null, scores.error)
    }

    @Test
    fun `stale cached scores are refreshed on open`() = runTest {
        repository.setScores(owner, feed)

        val viewModel = createViewModel()

        assertEquals(listOf(owner), repository.scoresRefreshRequests)
        assertTrue(viewModel.uiState.value.scores.showsProgress)
    }

    @Test
    fun `fresh data with an empty cache is refreshed anyway`() = runTest {
        repository.freshScores += owner

        createViewModel()

        assertEquals(listOf(owner), repository.scoresRefreshRequests)
    }

    @Test
    fun `pull to refresh updates fresh data`() = runTest {
        repository.setScores(owner, feed)
        repository.freshScores += owner
        val viewModel = createViewModel()
        assertTrue(repository.scoresRefreshRequests.isEmpty())

        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()

        assertEquals(listOf(owner), repository.scoresRefreshRequests)
        assertTrue(viewModel.uiState.value.scores.showsProgress)
    }

    @Test
    fun `pull to refresh shows the spinner until the progress flow completes`() = runTest {
        repository.setScores(owner, feed)
        repository.freshScores += owner
        val progress = Channel<FollowedLoadProgress>(Channel.UNLIMITED)
        val viewModel = createViewModel()
        repository.scoresRefresh = { progress.receiveAsFlow() }
        assertFalse(viewModel.uiState.value.scores.isUserRefreshing)

        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()
        assertTrue(viewModel.uiState.value.scores.isUserRefreshing)

        progress.trySend(FollowedLoadProgress(loaded = 1, failed = 0, total = 3))
        runCurrent()
        assertTrue(viewModel.uiState.value.scores.isUserRefreshing)

        progress.trySend(FollowedLoadProgress(loaded = 3, failed = 0, total = 3))
        progress.close()
        runCurrent()
        assertFalse(viewModel.uiState.value.scores.isUserRefreshing)
        assertFalse(viewModel.uiState.value.scores.isLoading)
    }

    @Test
    fun `the refresh on open does not show the spinner`() = runTest {
        val viewModel = createViewModel()

        assertTrue(viewModel.uiState.value.scores.isLoading)
        assertFalse(viewModel.uiState.value.scores.isUserRefreshing)
    }

    @Test
    fun `pull during the refresh on open shows the spinner until that refresh ends`() = runTest {
        val progress = Channel<FollowedLoadProgress>(Channel.UNLIMITED)
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        repository.scoresRefresh = { progress.receiveAsFlow() }
        myProfile.setMyPlayerId(owner)
        val viewModel = FollowedActivityViewModel(repository, myProfile)
        runCurrent()
        assertFalse(viewModel.uiState.value.scores.isUserRefreshing)

        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()
        assertTrue(viewModel.uiState.value.scores.isUserRefreshing)
        assertEquals(1, repository.scoresRefreshRequests.size)

        progress.close()
        runCurrent()
        assertFalse(viewModel.uiState.value.scores.isUserRefreshing)
    }

    @Test
    fun `pull while the freshness check runs refreshes even fresh data`() = runTest {
        repository.setScores(owner, feed)
        repository.freshScores += owner
        val gate = CompletableDeferred<Unit>()
        repository.scoresFreshGate = gate
        val viewModel = createViewModel()
        repository.scoresRefresh = { flowOf(FollowedLoadProgress(loaded = 1, failed = 0, total = 1)) }

        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()
        assertTrue(viewModel.uiState.value.scores.isUserRefreshing)
        gate.complete(Unit)
        runCurrent()

        assertEquals(listOf(owner), repository.scoresRefreshRequests)
        assertFalse(viewModel.uiState.value.scores.isUserRefreshing)
    }

    @Test
    fun `fresh ranking is not refreshed when its tab opens but stale one is`() = runTest {
        repository.setRanking(owner, listOf(SampleData.alice))
        repository.freshRanking += owner
        val viewModel = createViewModel()

        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking))
        runCurrent()
        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Scores))
        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking))
        runCurrent()

        assertTrue(repository.rankingRefreshRequests.isEmpty())
        assertFalse(viewModel.uiState.value.ranking.isLoading)

        repository.freshRanking.clear()
        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()
        assertEquals(listOf(owner), repository.rankingRefreshRequests)
    }

    @Test
    fun `scores freshness is separate from ranking freshness`() = runTest {
        repository.setScores(owner, feed)
        repository.freshScores += owner
        val viewModel = createViewModel()

        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking))
        runCurrent()

        assertTrue(repository.scoresRefreshRequests.isEmpty())
        assertEquals(listOf(owner), repository.rankingRefreshRequests)
    }

    @Test
    fun `a new owner is judged by their own freshness`() = runTest {
        val other = SampleData.bob.id
        repository.setScores(owner, feed)
        repository.freshScores += owner
        repository.setScores(other, feed.take(1))
        createViewModel()
        assertTrue(repository.scoresRefreshRequests.isEmpty())

        myProfile.setMyPlayerId(other)
        runCurrent()

        assertEquals(listOf(other), repository.scoresRefreshRequests)
    }

    @Test
    fun `progress is shown while loading and the bar goes away when done`() = runTest {
        val viewModel = createViewModel()
        assertTrue(viewModel.uiState.value.scores.showsProgress)

        scoresProgress.emit(FollowedLoadProgress(loaded = 0, failed = 0, total = 0))
        runCurrent()
        assertTrue(viewModel.uiState.value.scores.showsProgress)

        scoresProgress.emit(FollowedLoadProgress(loaded = 1, failed = 0, total = 3))
        runCurrent()
        assertEquals(1, viewModel.uiState.value.scores.progress?.loaded)
        assertTrue(viewModel.uiState.value.scores.showsProgress)

        scoresProgress.emit(FollowedLoadProgress(loaded = 3, failed = 0, total = 3))
        runCurrent()
        assertFalse(viewModel.uiState.value.scores.showsProgress)
    }

    @Test
    fun `a second refresh of the same tab does not start while one is running`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()

        assertEquals(1, repository.scoresRefreshRequests.size)
    }

    @Test
    fun `refresh starts again after the previous one is done`() = runTest {
        repository.scoresRefresh = { kotlinx.coroutines.flow.flowOf(FollowedLoadProgress(1, 0, 1)) }
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        myProfile.setMyPlayerId(owner)
        val viewModel = FollowedActivityViewModel(repository, myProfile)
        runCurrent()
        assertTrue(viewModel.uiState.value.scores.hasRefreshed)

        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()

        assertEquals(2, repository.scoresRefreshRequests.size)
    }

    @Test
    fun `rows cached before the refresh are remembered and later rows are not`() = runTest {
        repository.setScores(owner, feed.take(2))
        val viewModel = createViewModel()
        assertEquals(feed.take(2).map { it.listKey() }.toSet(), viewModel.uiState.value.scores.cachedKeys)

        repository.setScores(owner, feed)
        runCurrent()

        assertEquals(feed, viewModel.uiState.value.scores.items)
        assertEquals(2, viewModel.uiState.value.scores.cachedKeys?.size)
    }

    @Test
    fun `without a cache the snapshot is empty`() = runTest {
        val viewModel = createViewModel()

        assertEquals(emptySet<String>(), viewModel.uiState.value.scores.cachedKeys)
    }

    @Test
    fun `updates during loading are batched but the last one always arrives`() = runTest {
        val viewModel = createViewModel()
        repository.setScores(owner, feed.take(1))
        runCurrent()
        assertEquals(1, viewModel.uiState.value.scores.items.size)

        repository.setScores(owner, feed.take(2))
        runCurrent()
        repository.setScores(owner, feed.take(3))
        runCurrent()
        // Второе обновление прошло сразу после паузы первого, третье ждёт её конца.
        val during = viewModel.uiState.value.scores.items.size
        assertTrue(during < 3)

        advanceTimeBy(THROTTLE_WITH_MARGIN)
        runCurrent()

        assertEquals(3, viewModel.uiState.value.scores.items.size)
    }

    @Test
    fun `updates are not delayed when nothing is loading`() = runTest {
        repository.scoresRefresh = { kotlinx.coroutines.flow.flowOf(FollowedLoadProgress(1, 0, 1)) }
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        myProfile.setMyPlayerId(owner)
        val viewModel = FollowedActivityViewModel(repository, myProfile)
        runCurrent()

        repository.setScores(owner, feed.take(1))
        runCurrent()
        repository.setScores(owner, feed.take(2))
        runCurrent()

        assertEquals(2, viewModel.uiState.value.scores.items.size)
    }

    @Test
    fun `an error without a cache is kept for the error state`() = runTest {
        val viewModel = createViewModel()

        scoresProgress.emit(FollowedLoadProgress(0, 0, 0, error = DataError.Network))
        runCurrent()

        assertEquals(DataError.Network, viewModel.uiState.value.scores.error)
        assertTrue(viewModel.uiState.value.scores.items.isEmpty())
    }

    @Test
    fun `an error with a cache leaves the list in place`() = runTest {
        repository.setScores(owner, feed)
        val viewModel = createViewModel()

        scoresProgress.emit(FollowedLoadProgress(0, 0, 0, error = DataError.Network))
        runCurrent()

        assertEquals(DataError.Network, viewModel.uiState.value.scores.error)
        assertEquals(feed, viewModel.uiState.value.scores.items)
    }

    @Test
    fun `partial failures are not an error`() = runTest {
        val viewModel = createViewModel()

        scoresProgress.emit(FollowedLoadProgress(loaded = 2, failed = 1, total = 3))
        runCurrent()

        assertEquals(null, viewModel.uiState.value.scores.error)
    }

    @Test
    fun `unpinning resets the lists and refresh does nothing`() = runTest {
        repository.setScores(owner, feed)
        val viewModel = createViewModel()
        assertEquals(feed, viewModel.uiState.value.scores.items)

        myProfile.setMyPlayerId(null)
        runCurrent()
        viewModel.onEvent(FollowedActivityEvent.Refresh)
        runCurrent()

        assertEquals(FollowedOwner.NotPinned, viewModel.uiState.value.owner)
        assertTrue(viewModel.uiState.value.scores.items.isEmpty())
        assertEquals(1, repository.scoresRefreshRequests.size)
    }

    @Test
    fun `changing the pinned profile on the ranking tab restarts the ranking refresh for the new owner`() = runTest {
        val other = SampleData.bob.id
        val oldRanking = MutableSharedFlow<FollowedLoadProgress>(extraBufferCapacity = 16)
        val newRanking = MutableSharedFlow<FollowedLoadProgress>(extraBufferCapacity = 16)
        repository.setRanking(owner, listOf(SampleData.alice))
        repository.setRanking(other, listOf(SampleData.bob))
        val viewModel = createViewModel()
        repository.rankingRefresh = { if (it == owner) oldRanking else newRanking }
        viewModel.onEvent(FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking))
        runCurrent()
        assertEquals(listOf(owner), repository.rankingRefreshRequests)

        myProfile.setMyPlayerId(other)
        runCurrent()

        assertEquals(listOf(owner, other), repository.rankingRefreshRequests)
        val ranking = viewModel.uiState.value.ranking
        assertEquals(setOf(SampleData.bob.listKey()), ranking.cachedKeys)
        assertTrue(ranking.isLoading)
        // Прогресс прежнего владельца уже никуда не доходит.
        oldRanking.emit(FollowedLoadProgress(loaded = 1, failed = 0, total = 1))
        runCurrent()
        assertEquals(null, viewModel.uiState.value.ranking.progress)
        assertTrue(viewModel.uiState.value.ranking.isLoading)
        assertEquals(2, repository.scoresRefreshRequests.size)
    }

    private companion object {
        const val THROTTLE_WITH_MARGIN = 200L
    }
}
