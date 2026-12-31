package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHoldMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistViewModelTest {
    private val catalog = FakeMapCatalogRepository(playlistMaps = mapOf(7 to SampleData.beatMaps.take(2)))

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun playlistTest(
        vararg args: Pair<String, Any?>,
        body: suspend TestScope.(PlaylistViewModel) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = PlaylistViewModel(SavedStateHandle(mapOf(*args)), catalog)
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `header comes from the route and the count from the server`() = playlistTest(
        "playlistId" to 7,
        "title" to "Pack",
        "owner" to "Team",
        "description" to " About\u200B it ",
        "coverUrl" to "cover",
    ) { viewModel ->
        val header = PlaylistHeader("Pack", "Team", "About it", "cover")
        assertEquals(PlaylistUiState(header, PlaylistMapCount.Loading), viewModel.uiState.value)

        runCurrent()

        assertEquals(PlaylistUiState(header, PlaylistMapCount.Loaded(2)), viewModel.uiState.value)
    }

    @Test
    fun `maps are the maps of this playlist`() = playlistTest("playlistId" to 7) { viewModel ->
        assertEquals(SampleData.beatMaps.take(2), viewModel.maps.asSnapshot())
        assertEquals(listOf(7), catalog.playlistRequests)
    }

    @Test
    fun `retry loads a failed count again`() {
        catalog.error = DataError.Network
        playlistTest("playlistId" to 7) { viewModel ->
            runCurrent()
            assertEquals(PlaylistMapCount.Unknown, viewModel.uiState.value.mapCount)

            catalog.error = null
            viewModel.onEvent(PlaylistEvent.Retry)
            advanceTimeBy(RetryHoldMillis)
            assertEquals(PlaylistMapCount.Loading, viewModel.uiState.value.mapCount)

            runCurrent()
            assertEquals(PlaylistMapCount.Loaded(2), viewModel.uiState.value.mapCount)
        }
    }

    @Test
    fun `retry of the list keeps a known count`() = playlistTest("playlistId" to 7) { viewModel ->
        runCurrent()

        catalog.error = DataError.Network
        viewModel.onEvent(PlaylistEvent.Retry)
        runCurrent()

        assertEquals(PlaylistMapCount.Loaded(2), viewModel.uiState.value.mapCount)
    }
}
