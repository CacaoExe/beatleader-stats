package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapsViewModelTest {
    /** Пять карт с обложками, у второй обложки нет. */
    private val maps = (1..5).map { index ->
        val sample = SampleData.beatMaps.first()
        sample.copy(id = "m$index", info = sample.info.copy(coverUrl = "cover$index".takeIf { index != 2 }))
    }
    private val catalog = FakeMapCatalogRepository(
        maps = maps,
        trending = { maps.map { TrendingMap(it, plays = 1, upvotes = null) } },
    )

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun mapsTest(repository: MapCatalogRepository = catalog, body: suspend TestScope.(MapsViewModel) -> Unit) =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val viewModel = MapsViewModel(repository)
            viewModel.onEvent(MapsEvent.Shown)
            runCurrent()
            body(viewModel)
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `cards show covers of the first maps`() = mapsTest { viewModel ->
        val covers = viewModel.uiState.value.covers

        assertEquals(listOf("cover1", "cover3", "cover4"), covers[MapsCard.Ranked])
        assertEquals(listOf("cover1", "cover3", "cover4"), covers[MapsCard.Curated])
        // Для Trending запрошены только три карты.
        assertEquals(listOf("cover1", "cover3"), covers[MapsCard.Trending])
        assertEquals(
            listOf(MapListSection.Ranked, MapListSection.Curated),
            catalog.mapQueries.map { it.section },
        )
        assertEquals(listOf(TrendingKind.Today), catalog.trendingRequests)
    }

    @Test
    fun `return to the screen loads only what is missing`() {
        catalog.error = DataError.Network
        mapsTest { viewModel ->
            assertEquals(emptyMap<MapsCard, List<String>>(), viewModel.uiState.value.covers)

            catalog.error = null
            viewModel.onEvent(MapsEvent.Shown)
            runCurrent()
            assertEquals(MapsCard.entries.toSet(), viewModel.uiState.value.covers.keys)

            viewModel.onEvent(MapsEvent.Shown)
            runCurrent()
            assertEquals(2, catalog.trendingRequests.size)
            assertEquals(4, catalog.mapQueries.size)
        }
    }

    @Test
    fun `a section that never answers does not hold the others`() {
        val silent = object : MapCatalogRepository by catalog {
            override fun observeMaps(
                section: MapListSection,
                sort: MapListSort,
                filter: MapListFilter,
            ): Flow<PagingData<BeatMap>> =
                if (section == MapListSection.Ranked) emptyFlow() else catalog.observeMaps(section, sort, filter)
        }
        mapsTest(silent) { viewModel ->
            assertEquals(setOf(MapsCard.Trending, MapsCard.Curated), viewModel.uiState.value.covers.keys)
        }
    }
}
