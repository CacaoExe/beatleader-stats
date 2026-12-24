package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.RetryHoldMillis
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClanViewModelTest {
    private lateinit var repository: FakeClanRepository

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        tag: String = "UKR",
        dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
        handle: SavedStateHandle = SavedStateHandle(mapOf(ClanDestination.ARG_TAG to tag)),
        history: List<ClanHistoryPoint> = SampleClans.history,
        preferences: ListPreferencesRepository = FakeListPreferencesRepository(),
    ): ClanViewModel {
        Dispatchers.setMain(dispatcher)
        repository = FakeClanRepository(
            details = listOf(SampleClans.ukrDetails),
            members = SampleClans.members,
            maps = SampleClans.maps,
            history = history,
        )
        return ClanViewModel(handle, repository, preferences)
    }

    @Test
    fun `starts loading on the members tab`() = runTest {
        val state = viewModel().uiState.value

        assertEquals(ClanHeader.Loading, state.header)
        assertEquals(ClanTab.Members, state.tab)
        assertEquals("UKR", state.tag)
    }

    @Test
    fun `loads the clan header by tag`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(ClanHeader.Loaded(SampleClans.ukrDetails), viewModel.uiState.value.header)
    }

    @Test
    fun `unknown clan fails with not found`() = runTest {
        val viewModel = viewModel(tag = "NOPE")
        advanceUntilIdle()

        assertEquals(ClanHeader.Failed(DataError.NotFound), viewModel.uiState.value.header)
    }

    @Test
    fun `retry reloads the header after an error`() = runTest {
        val viewModel = viewModel()
        repository.error = DataError.Network
        viewModel.onEvent(ClanEvent.Retry)
        advanceUntilIdle()
        assertEquals(ClanHeader.Failed(DataError.Network), viewModel.uiState.value.header)

        repository.error = null
        viewModel.onEvent(ClanEvent.Retry)
        assertEquals(ClanHeader.Loading, viewModel.uiState.value.header)
        advanceUntilIdle()

        assertEquals(ClanHeader.Loaded(SampleClans.ukrDetails), viewModel.uiState.value.header)
    }

    @Test
    fun `retry shows the loading long enough to notice`() = runTest {
        val viewModel = viewModel(tag = "NOPE")
        // Первая загрузка ничего не ждёт.
        runCurrent()
        assertEquals(ClanHeader.Failed(DataError.NotFound), viewModel.uiState.value.header)

        viewModel.onEvent(ClanEvent.Retry)
        advanceTimeBy(RetryHoldMillis)
        assertEquals(ClanHeader.Loading, viewModel.uiState.value.header)

        runCurrent()
        assertEquals(ClanHeader.Failed(DataError.NotFound), viewModel.uiState.value.header)
    }

    @Test
    fun `tab selection switches the tab and keeps the header`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onEvent(ClanEvent.TabSelected(ClanTab.Maps))
        assertEquals(ClanTab.Maps, viewModel.uiState.value.tab)
        assertEquals(ClanHeader.Loaded(SampleClans.ukrDetails), viewModel.uiState.value.header)

        viewModel.onEvent(ClanEvent.TabSelected(ClanTab.Members))
        assertEquals(ClanTab.Members, viewModel.uiState.value.tab)
    }

    @Test
    fun `members are the clan members from the repository`() = runTest {
        val viewModel = viewModel(dispatcher = UnconfinedTestDispatcher(testScheduler))

        assertEquals(SampleClans.members, viewModel.members(ClanMemberSort.Pp).asSnapshot())
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `maps are the clan maps from the repository`() = runTest {
        val viewModel = viewModel(dispatcher = UnconfinedTestDispatcher(testScheduler))

        assertEquals(SampleClans.maps, viewModel.maps(ClanMapSort.CapturedFirst).asSnapshot())
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `history is requested by the numeric id after the header`() = runTest {
        val viewModel = viewModel()
        assertNull(viewModel.uiState.value.history)
        assertEquals(emptyList<Int>(), repository.historyRequests)
        advanceUntilIdle()

        assertEquals(listOf(SampleClans.ukr.id), repository.historyRequests)
        assertEquals(SampleClans.history, viewModel.uiState.value.history)
        assertEquals(ClanHistoryMode.Captured, viewModel.uiState.value.historyMode)
    }

    @Test
    fun `history of a clan without captures opens on pp`() = runTest {
        val viewModel = viewModel(history = SampleClans.history.map { it.copy(capturedMapsCount = 0) })
        advanceUntilIdle()

        assertEquals(ClanHistoryMode.Pp, viewModel.uiState.value.historyMode)
        viewModel.onEvent(ClanEvent.HistoryModeSelected(ClanHistoryMode.Captured))
        assertEquals(ClanHistoryMode.Captured, viewModel.uiState.value.historyMode)
    }

    @Test
    fun `one capture in the past is enough to open on captured`() = runTest {
        val history = SampleClans.history.mapIndexed { index, point ->
            point.copy(capturedMapsCount = if (index == 0) 1 else 0)
        }
        val viewModel = viewModel(history = history)
        advanceUntilIdle()

        assertEquals(ClanHistoryMode.Captured, viewModel.uiState.value.historyMode)
    }

    @Test
    fun `failed history leaves the screen without the chart`() = runTest {
        val viewModel = viewModel()
        repository.historyError = DataError.Network
        advanceUntilIdle()

        assertEquals(emptyList<ClanHistoryPoint>(), viewModel.uiState.value.history)
        assertEquals(ClanHeader.Loaded(SampleClans.ukrDetails), viewModel.uiState.value.header)
    }

    @Test
    fun `history is not requested when the header failed`() = runTest {
        viewModel(tag = "NOPE")
        advanceUntilIdle()

        assertEquals(emptyList<Int>(), repository.historyRequests)
    }

    @Test
    fun `every sort has its own list and it is requested once`() = runTest {
        val viewModel = viewModel()

        val byAccuracy = viewModel.members(ClanMemberSort.Accuracy)
        viewModel.members(ClanMemberSort.Pp)
        assertSame(byAccuracy, viewModel.members(ClanMemberSort.Accuracy))
        viewModel.maps(ClanMapSort.EasiestToLose)
        viewModel.maps(ClanMapSort.EasiestToLose)

        assertEquals(listOf(ClanMemberSort.Accuracy, ClanMemberSort.Pp), repository.memberSorts)
        assertEquals(listOf(ClanMapSort.EasiestToLose), repository.mapSorts)
    }

    @Test
    fun `sorts start with the default order and follow the choice`() = runTest {
        val viewModel = viewModel()
        assertEquals(ClanMemberSort.Pp, viewModel.uiState.value.memberSort)
        assertEquals(ClanMapSort.CapturedFirst, viewModel.uiState.value.mapSort)

        viewModel.onEvent(ClanEvent.MemberSortSelected(ClanMemberSort.Accuracy))
        viewModel.onEvent(ClanEvent.MapSortSelected(ClanMapSort.EasiestToCapture))

        assertEquals(ClanMemberSort.Accuracy, viewModel.uiState.value.memberSort)
        assertEquals(ClanMapSort.EasiestToCapture, viewModel.uiState.value.mapSort)
    }

    @Test
    fun `selected tab is restored from the saved state`() = runTest {
        val handle = SavedStateHandle(mapOf(ClanDestination.ARG_TAG to "UKR", "tab" to ClanTab.Maps.name))

        assertEquals(ClanTab.Maps, viewModel(handle = handle).uiState.value.tab)
    }

    @Test
    fun `unknown saved tab falls back to members`() = runTest {
        val handle = SavedStateHandle(mapOf(ClanDestination.ARG_TAG to "UKR", "tab" to "Nope"))

        assertEquals(ClanTab.Members, viewModel(handle = handle).uiState.value.tab)
    }

    @Test
    fun `a chosen tab survives a recreated view model`() = runTest {
        val handle = SavedStateHandle(mapOf(ClanDestination.ARG_TAG to "UKR"))
        viewModel(handle = handle).onEvent(ClanEvent.TabSelected(ClanTab.Maps))

        assertEquals(ClanTab.Maps, viewModel(handle = handle).uiState.value.tab)
    }

    @Test
    fun `history is collapsed until it is expanded and the choice is shared by all the clans`() = runTest {
        val preferences = FakeListPreferencesRepository()
        val viewModel = viewModel(preferences = preferences)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.historyExpanded)

        viewModel.onEvent(ClanEvent.HistoryExpandedChanged(true))
        assertTrue(viewModel.uiState.value.historyExpanded, "the card must react before the write ends")
        advanceUntilIdle()

        assertEquals(true, preferences.clanHistoryExpanded.first())
        val other = viewModel(tag = "CATT", preferences = preferences)
        advanceUntilIdle()
        assertTrue(other.uiState.value.historyExpanded)
    }

    @Test
    fun `history can be collapsed again and stays so`() = runTest {
        val preferences = FakeListPreferencesRepository(initialClanHistoryExpanded = true)
        val viewModel = viewModel(preferences = preferences)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.historyExpanded)

        viewModel.onEvent(ClanEvent.HistoryExpandedChanged(false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.historyExpanded)
        assertEquals(false, preferences.clanHistoryExpanded.first())
    }

    @Test
    fun `an open page follows the choice made on another one`() = runTest {
        val preferences = FakeListPreferencesRepository()
        val below = viewModel(preferences = preferences)
        val above = viewModel(preferences = preferences)
        advanceUntilIdle()

        above.onEvent(ClanEvent.HistoryExpandedChanged(true))
        advanceUntilIdle()

        assertTrue(below.uiState.value.historyExpanded)
    }

    @Test
    fun `a late read does not override the choice even if the write failed`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val stored = FakeListPreferencesRepository(initialClanHistoryExpanded = false)
        // Как при полном диске: репозиторий пишет сбой в лог и ничего не сохраняет.
        val preferences = object : ListPreferencesRepository by stored {
            override val clanHistoryExpanded: Flow<Boolean?> = flow {
                gate.await()
                emitAll(stored.clanHistoryExpanded)
            }

            override suspend fun setClanHistoryExpanded(value: Boolean) = Unit
        }
        val viewModel = viewModel(preferences = preferences)
        advanceUntilIdle()
        viewModel.onEvent(ClanEvent.HistoryExpandedChanged(true))

        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.historyExpanded)
        assertEquals(ClanHeader.Loaded(SampleClans.ukrDetails), viewModel.uiState.value.header)
    }

    @Test
    fun `the choice is saved even if the page is closed right away`() = runTest {
        val write = CompletableDeferred<Unit>()
        val stored = FakeListPreferencesRepository()
        val slow = object : ListPreferencesRepository by stored {
            override suspend fun setClanHistoryExpanded(value: Boolean) {
                write.await()
                stored.setClanHistoryExpanded(value)
            }
        }
        val viewModel = viewModel(preferences = slow)
        viewModel.onEvent(ClanEvent.HistoryExpandedChanged(true))
        advanceUntilIdle()

        viewModel.viewModelScope.cancel()
        write.complete(Unit)
        advanceUntilIdle()

        assertEquals(true, stored.clanHistoryExpanded.first())
    }

    @Test
    fun `reloading the page keeps the history expanded`() = runTest {
        val viewModel = viewModel()
        viewModel.onEvent(ClanEvent.HistoryExpandedChanged(true))

        viewModel.onEvent(ClanEvent.Retry)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.historyExpanded)
    }
}
