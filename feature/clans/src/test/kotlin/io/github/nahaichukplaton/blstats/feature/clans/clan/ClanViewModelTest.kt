package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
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
    ): ClanViewModel {
        Dispatchers.setMain(dispatcher)
        repository = FakeClanRepository(
            details = listOf(SampleClans.ukrDetails),
            members = SampleClans.members,
            maps = SampleClans.capturedMaps,
        )
        return ClanViewModel(handle, repository)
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

        assertEquals(SampleClans.members, viewModel.members.asSnapshot())
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `captured maps are the clan maps from the repository`() = runTest {
        val viewModel = viewModel(dispatcher = UnconfinedTestDispatcher(testScheduler))

        assertEquals(SampleClans.capturedMaps, viewModel.capturedMaps.asSnapshot())
        viewModel.viewModelScope.cancel()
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
}
