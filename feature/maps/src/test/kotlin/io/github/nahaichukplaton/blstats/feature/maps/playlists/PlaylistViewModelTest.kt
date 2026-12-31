package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHoldMillis
import kotlinx.coroutines.CompletableDeferred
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

    /** Каждый запрос числа карт ждёт своего ответа из [answers]. */
    private class SlowCountCatalog(
        private val answers: List<CompletableDeferred<DataResult<Int>>>,
    ) : MapCatalogRepository by FakeMapCatalogRepository() {
        var requests = 0
            private set

        override suspend fun getPlaylistMapCount(playlistId: Int): DataResult<Int> = answers[requests++].await()
    }

    private val answers = List(3) { CompletableDeferred<DataResult<Int>>() }
    private val slowCatalog = SlowCountCatalog(answers)
    private val failure = DataResult.Failure(DataError.Network)

    private fun playlistTest(
        vararg args: Pair<String, Any?>,
        catalog: MapCatalogRepository = this.catalog,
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
    fun `retry pressed while the count is loading repeats it after a failure`() =
        playlistTest("playlistId" to 7, catalog = slowCatalog) { viewModel ->
            runCurrent()
            viewModel.onEvent(PlaylistEvent.Retry)
            viewModel.onEvent(PlaylistEvent.Retry)
            runCurrent()
            assertEquals(1, slowCatalog.requests)

            answers[0].complete(failure)
            runCurrent()
            assertEquals(2, slowCatalog.requests)
            assertEquals(PlaylistMapCount.Loading, viewModel.uiState.value.mapCount)

            answers[1].complete(DataResult.Success(5))
            runCurrent()
            assertEquals(PlaylistMapCount.Loaded(5), viewModel.uiState.value.mapCount)
        }

    @Test
    fun `one retry repeats the count once`() =
        playlistTest("playlistId" to 7, catalog = slowCatalog) { viewModel ->
            runCurrent()
            viewModel.onEvent(PlaylistEvent.Retry)
            answers.forEach { it.complete(failure) }
            runCurrent()

            assertEquals(2, slowCatalog.requests)
            assertEquals(PlaylistMapCount.Unknown, viewModel.uiState.value.mapCount)
        }

    @Test
    fun `retry pressed before a successful count changes nothing`() =
        playlistTest("playlistId" to 7, catalog = slowCatalog) { viewModel ->
            runCurrent()
            viewModel.onEvent(PlaylistEvent.Retry)
            answers[0].complete(DataResult.Success(5))
            runCurrent()

            assertEquals(1, slowCatalog.requests)
            assertEquals(PlaylistMapCount.Loaded(5), viewModel.uiState.value.mapCount)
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
