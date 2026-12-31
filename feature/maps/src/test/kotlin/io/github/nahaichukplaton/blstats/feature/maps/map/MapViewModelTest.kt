package io.github.nahaichukplaton.blstats.feature.maps.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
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
class MapViewModelTest {
    private val map = SampleData.beatMaps.first()
    private val catalog = FakeMapCatalogRepository()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun mapTest(vararg args: Pair<String, Any?>, body: suspend TestScope.(MapViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = MapViewModel(SavedStateHandle(mapOf(*args)), catalog)
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `known header is shown until the map is loaded`() = mapTest(
        "hash" to map.info.hash,
        "name" to "Row name",
        "author" to "Row author",
        "mapper" to "Row mapper",
        "coverUrl" to "cover",
    ) { viewModel ->
        assertEquals(
            MapUiState(MapHeader("Row name", "Row author", "Row mapper", "cover"), MapContent.Loading),
            viewModel.uiState.value,
        )

        runCurrent()

        val info = map.info
        assertEquals(
            MapUiState(MapHeader(info.name, info.author, info.mapper, info.coverUrl), MapContent.Loaded(map)),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `failure keeps the header and a retry loads the map`() {
        catalog.error = DataError.Network
        mapTest("hash" to map.info.hash, "name" to "Row name") { viewModel ->
            runCurrent()
            assertEquals("Row name", viewModel.uiState.value.header.name)
            assertEquals(MapContent.Failed(DataError.Network), viewModel.uiState.value.content)

            catalog.error = null
            viewModel.onEvent(MapEvent.Retry)
            advanceTimeBy(RetryHoldMillis)
            assertEquals(MapContent.Loading, viewModel.uiState.value.content)

            runCurrent()
            assertEquals(MapContent.Loaded(map), viewModel.uiState.value.content)
        }
    }

    @Test
    fun `unknown map is not found`() = mapTest("hash" to "gone") { viewModel ->
        runCurrent()

        assertEquals(MapContent.Failed(DataError.NotFound), viewModel.uiState.value.content)
    }
}
