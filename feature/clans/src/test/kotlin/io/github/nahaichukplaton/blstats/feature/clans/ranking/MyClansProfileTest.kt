package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.RetryHoldMillis
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

/** «My clans» в [ClanRankingViewModel] в зависимости от закреплённого профиля. */
@OptIn(ExperimentalCoroutinesApi::class)
class MyClansProfileTest {
    private val profile = FakeMyProfileRepository()

    /** Ответы на загрузку кланов по порядку; каждый приходит, когда его завершит тест. */
    private val answers = List(3) { CompletableDeferred<List<ClanSummary>>() }
    private var requests = 0
    private val clans = object : ClanRepository by FakeClanRepository(clans = SampleClans.summaries) {
        override fun observeMyClans(): Flow<List<ClanSummary>> = flow {
            emit(answers[requests++].await())
            awaitCancellation()
        }
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun rankingTest(
        myProfile: MyProfileRepository = profile,
        body: suspend TestScope.(ClanRankingViewModel) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = ClanRankingViewModel(SavedStateHandle(), clans, myProfile, FakeListPreferencesRepository())
        runCurrent()
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    /** Чтение профиля: [read] выполняется перед каждой подпиской. */
    private fun reading(read: suspend () -> Unit) = object : MyProfileRepository by profile {
        override val myPlayerId: Flow<String?> = flow {
            read()
            emitAll(profile.myPlayerId)
        }
    }

    private fun ClanRankingViewModel.assertLoading() {
        assertNull(uiState.value.myClans)
        assertFalse(uiState.value.needsProfile)
    }

    @Test
    fun `hint does not show until the profile is read`() {
        val gate = CompletableDeferred<Unit>()
        rankingTest(reading { gate.await() }) { viewModel ->
            viewModel.assertLoading()

            gate.complete(Unit)
            runCurrent()

            assertTrue(viewModel.uiState.value.needsProfile)
            assertEquals(0, requests)
        }
    }

    @Test
    fun `pinned profile loads its clans and another one loads its own`() = rankingTest { viewModel ->
        profile.setMyPlayerId("a")
        runCurrent()
        viewModel.assertLoading()
        answers[0].complete(listOf(SampleClans.ukr))
        runCurrent()
        assertEquals(listOf(SampleClans.ukr), viewModel.uiState.value.myClans)

        // Кланы прежнего профиля не остаются, и пустым список не притворяется.
        profile.setMyPlayerId("b")
        runCurrent()
        viewModel.assertLoading()
        answers[1].complete(emptyList())
        runCurrent()
        assertEquals(emptyList<ClanSummary>(), viewModel.uiState.value.myClans)
        assertFalse(viewModel.uiState.value.needsProfile)

        profile.setMyPlayerId(null)
        runCurrent()
        assertTrue(viewModel.uiState.value.needsProfile)
        assertNull(viewModel.uiState.value.myClans)
    }

    @Test
    fun `retry of the ranking leaves the hint alone`() = rankingTest { viewModel ->
        viewModel.onEvent(ClanRankingEvent.Retry)
        runCurrent()

        assertTrue(viewModel.uiState.value.needsProfile)
        assertEquals(0, requests)
    }

    @Test
    fun `profile that could not be read can be retried`() {
        runBlocking { profile.setMyPlayerId("a") }
        var fails = true
        rankingTest(reading { if (fails) throw IOException("disk") }) { viewModel ->
            assertEquals(emptyList<ClanSummary>(), viewModel.uiState.value.myClans)
            assertFalse(viewModel.uiState.value.needsProfile)

            fails = false
            answers[0].complete(listOf(SampleClans.ukr))
            viewModel.onEvent(ClanRankingEvent.Retry)
            runCurrent()
            viewModel.assertLoading()
            advanceTimeBy(RetryHoldMillis + 1)

            assertEquals(listOf(SampleClans.ukr), viewModel.uiState.value.myClans)
        }
    }
}
