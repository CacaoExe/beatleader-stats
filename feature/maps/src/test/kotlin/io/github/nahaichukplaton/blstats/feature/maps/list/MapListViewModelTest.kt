package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.data.repository.mapListSort
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository.MapQuery
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
import org.junit.jupiter.api.Test

private const val Debounce = MapListViewModel.DebounceMillis

@OptIn(ExperimentalCoroutinesApi::class)
class MapListViewModelTest {
    private val catalog = FakeMapCatalogRepository()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun listTest(
        section: String? = MapListSection.Ranked.name,
        preferences: ListPreferencesRepository = FakeListPreferencesRepository(),
        handle: SavedStateHandle = SavedStateHandle(mapOf(MapListDestination.ARG_SECTION to section)),
        body: suspend TestScope.(MapListViewModel) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = MapListViewModel(handle, catalog, preferences)
        runCurrent()
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    private fun saved(sort: MapListSort) =
        FakeListPreferencesRepository(initialSortNames = mapOf(SortScope.Maps to sort.name))

    private fun filters() = catalog.mapQueries.map { it.filter }

    @Test
    fun `each section loads its own newest maps`() {
        MapListSection.entries.forEach { section ->
            listTest(section = section.name) { viewModel ->
                assertEquals(section, viewModel.uiState.value.section)
                assertEquals(SampleData.beatMaps, viewModel.list.value?.maps?.asSnapshot())
                assertEquals(MapQuery(section, MapListSort.Newest, MapListFilter()), catalog.mapQueries.last())
            }
        }
        assertEquals(MapListSection.entries.size, catalog.mapQueries.size)
    }

    @Test
    fun `unknown section shows all maps`() = listTest(section = "Gone") { viewModel ->
        assertEquals(MapListSection.All, viewModel.uiState.value.section)
    }

    @Test
    fun `nothing is requested until the saved sort is read`() {
        val gate = CompletableDeferred<Unit>()
        val stored = saved(MapListSort.Plays)
        val slow = object : ListPreferencesRepository by stored {
            override fun sortName(scope: SortScope): Flow<String?> = flow {
                gate.await()
                emitAll(stored.sortName(scope))
            }
        }
        listTest(preferences = slow) { viewModel ->
            assertNull(viewModel.uiState.value.sort)
            assertEquals(emptyList<MapQuery>(), catalog.mapQueries)

            gate.complete(Unit)
            runCurrent()

            assertEquals(MapListSort.Plays, viewModel.uiState.value.sort)
            assertEquals(MapListSort.Plays, catalog.mapQueries.single().sort)
        }
    }

    @Test
    fun `chosen sort reloads the list and is saved`() {
        val preferences = FakeListPreferencesRepository()
        listTest(preferences = preferences) { viewModel ->
            viewModel.onEvent(MapListEvent.SortSelected(MapListSort.Stars))
            runCurrent()

            assertEquals(MapListSort.Stars, catalog.mapQueries.last().sort)
            assertEquals(MapListQuery(MapListSort.Stars), viewModel.list.value?.query)
            assertEquals(MapListSort.Stars, preferences.mapListSort().first())
        }
    }

    @Test
    fun `sort is saved even if the screen is closed right away`() {
        val write = CompletableDeferred<Unit>()
        val stored = FakeListPreferencesRepository()
        val slow = object : ListPreferencesRepository by stored {
            override suspend fun setSortName(scope: SortScope, name: String) {
                write.await()
                stored.setSortName(scope, name)
            }
        }
        listTest(preferences = slow) { viewModel ->
            viewModel.onEvent(MapListEvent.SortSelected(MapListSort.Votes))
            runCurrent()
            viewModel.viewModelScope.cancel()
            write.complete(Unit)
            runCurrent()

            assertEquals(MapListSort.Votes, stored.mapListSort().first())
        }
    }

    @Test
    fun `stars sort is for ranked maps only and stays saved`() {
        val preferences = saved(MapListSort.Stars)
        listOf(MapListSection.Curated, MapListSection.All).forEach { section ->
            listTest(section = section.name, preferences = preferences) { viewModel ->
                val state = viewModel.uiState.value
                assertEquals(MapListSort.Newest, state.sort)
                assertEquals(MapListSort.entries - MapListSort.Stars, state.sortOptions)
                assertEquals(MapListSort.Newest, catalog.mapQueries.last().sort)
                assertEquals(MapListSort.Stars, preferences.mapListSort().first())
            }
        }
        listTest(preferences = preferences) { viewModel ->
            assertEquals(MapListSort.Stars, viewModel.uiState.value.sort)
            assertEquals(MapListSort.entries, viewModel.uiState.value.sortOptions)
        }
    }

    @Test
    fun `search waits for a pause, is trimmed and keeps the sort`() =
        listTest(preferences = saved(MapListSort.Plays)) { viewModel ->
            viewModel.onEvent(MapListEvent.QueryChanged(" ne"))
            advanceTimeBy(Debounce - 1)
            viewModel.onEvent(MapListEvent.QueryChanged(" neon "))
            advanceTimeBy(Debounce)
            assertEquals(1, catalog.mapQueries.size)
            assertEquals(" neon ", viewModel.uiState.value.query)

            runCurrent()

            assertEquals(MapListQuery(MapListSort.Plays, "neon"), viewModel.list.value?.query)
            assertEquals(MapListFilter(search = "neon"), filters().last())
            assertEquals(2, catalog.mapQueries.size)
        }

    @Test
    fun `cleared search returns the whole list at once and the search key skips the pause`() = listTest { viewModel ->
        viewModel.onEvent(MapListEvent.QueryChanged("neon"))
        viewModel.onEvent(MapListEvent.SearchSubmitted)
        runCurrent()
        assertEquals("neon", filters().last().search)

        viewModel.onEvent(MapListEvent.QueryChanged(""))
        runCurrent()
        advanceTimeBy(Debounce * 2)

        assertEquals(listOf("", "neon", ""), filters().map { it.search })
    }

    @Test
    fun `too long query is cut without breaking an emoji`() = listTest { viewModel ->
        val fits = "a".repeat(MapListViewModel.MaxQueryLength - 1)

        viewModel.onEvent(MapListEvent.QueryChanged(fits + "\uD83D\uDC31"))

        assertEquals(fits, viewModel.uiState.value.query)
    }

    @Test
    fun `stars are requested only when the slider is released`() = listTest { viewModel ->
        viewModel.onEvent(MapListEvent.StarsChanged(from = 5, to = 15))
        viewModel.onEvent(MapListEvent.StarsChanged(from = 8, to = 15))
        viewModel.onEvent(MapListEvent.StarsChanged(from = 8, to = 10))
        advanceTimeBy(Debounce * 2)
        assertEquals(StarsRange(8, 10), viewModel.uiState.value.stars)
        assertEquals(1, catalog.mapQueries.size)

        viewModel.onEvent(MapListEvent.StarsApplied)
        runCurrent()

        assertEquals(MapListFilter(starsFrom = 8.0, starsTo = 10.0), filters().last())
        assertEquals(StarsRange(8, 10), viewModel.list.value?.query?.stars)
    }

    @Test
    fun `the right edge is sent as no upper limit`() = listTest { viewModel ->
        viewModel.onEvent(MapListEvent.StarsChanged(from = 12, to = StarsRange.Max))
        viewModel.onEvent(MapListEvent.StarsApplied)
        runCurrent()

        assertEquals(MapListFilter(starsFrom = 12.0, starsTo = null), filters().last())
    }

    @Test
    fun `reset loads all stars again and keeps the card open`() = listTest { viewModel ->
        viewModel.onEvent(MapListEvent.StarsToggled)
        viewModel.onEvent(MapListEvent.StarsChanged(from = 8, to = 10))
        viewModel.onEvent(MapListEvent.StarsApplied)
        runCurrent()

        viewModel.onEvent(MapListEvent.StarsReset)
        runCurrent()

        assertEquals(StarsRange.All, viewModel.uiState.value.stars)
        assertEquals(true, viewModel.uiState.value.starsExpanded)
        assertEquals(MapListFilter(), filters().last())
    }

    @Test
    fun `search and stars survive the death of the process`() {
        val handle = SavedStateHandle(mapOf(MapListDestination.ARG_SECTION to MapListSection.Ranked.name))
        listTest(handle = handle) { viewModel ->
            viewModel.onEvent(MapListEvent.QueryChanged("neon "))
            viewModel.onEvent(MapListEvent.StarsChanged(from = 8, to = 10))
            viewModel.onEvent(MapListEvent.StarsApplied)
        }
        catalog.mapQueries.clear()

        listTest(handle = handle) { viewModel ->
            assertEquals("neon ", viewModel.uiState.value.query)
            assertEquals(StarsRange(8, 10), viewModel.uiState.value.stars)
            // Сразу нужный список, без лишнего запроса всего раздела.
            assertEquals(listOf(MapListFilter(search = "neon", starsFrom = 8.0, starsTo = 10.0)), filters())

            viewModel.onEvent(MapListEvent.QueryChanged(""))
            viewModel.onEvent(MapListEvent.StarsReset)
        }
        catalog.mapQueries.clear()

        listTest(handle = handle) { viewModel ->
            assertEquals("", viewModel.uiState.value.query)
            assertEquals(StarsRange.All, viewModel.uiState.value.stars)
            assertEquals(listOf(MapListFilter()), filters())
        }
    }

    @Test
    fun `other sections never send stars`() = listTest(section = MapListSection.Curated.name) { viewModel ->
        assertFalse(viewModel.uiState.value.hasStars)

        viewModel.onEvent(MapListEvent.StarsChanged(from = 8, to = 10))
        viewModel.onEvent(MapListEvent.StarsApplied)
        runCurrent()

        assertEquals(listOf(MapListFilter()), filters())
    }
}
