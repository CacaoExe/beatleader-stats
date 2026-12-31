package io.github.nahaichukplaton.blstats.core.testing.repository

import androidx.paging.LoadState
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.coroutines.EmptyCoroutineContext

class FakeMapCatalogRepositoryTest {
    private val repository = FakeMapCatalogRepository()
    private val playlist = SampleData.featuredPlaylists.first()

    @Test
    fun `lists are a single page and queries are recorded`() = runTest {
        val maps = repository.observeMaps(MapListSection.Ranked, MapListSort.Name, MapListFilter("x")).asSnapshot()

        assertEquals(SampleData.beatMaps, maps)
        assertEquals(
            listOf(
                FakeMapCatalogRepository.MapQuery(MapListSection.Ranked, MapListSort.Name, MapListFilter("x")),
            ),
            repository.mapQueries,
        )
    }

    @Test
    fun `the error reaches both lists and single requests`() = runTest {
        repository.error = DataError.Network

        val presenter = StatesPresenter<BeatMap>()

        presenter.collectFrom(repository.observeMaps(MapListSection.All).first())

        val refresh = presenter.loadStateFlow.value?.refresh as LoadState.Error
        assertEquals(DataError.Network, (refresh.error as DataErrorException).error)
        assertEquals(0, presenter.size)
        assertEquals(DataResult.Failure(DataError.Network), repository.getMap(SampleData.maps.first().hash))
    }

    @Test
    fun `trending has plays or upvotes like the server`() = runTest {
        suspend fun numbers(kind: TrendingKind): Pair<Boolean, Boolean> {
            val first = (repository.getTrending(kind) as DataResult.Success).data.first()
            return (first.plays != null) to (first.upvotes != null)
        }

        assertEquals(true to false, numbers(TrendingKind.Today))
        assertEquals(true to false, numbers(TrendingKind.NewPopular))
        assertEquals(false to false, numbers(TrendingKind.TopVoted))
        assertEquals(false to true, numbers(TrendingKind.BeatSaver))
    }

    @Test
    fun `first maps are cut to the count and recorded`() = runTest {
        val maps = repository.getFirstMaps(MapListSection.Ranked, count = 2)

        assertEquals(DataResult.Success(SampleData.beatMaps.take(2)), maps)
        assertEquals(listOf(MapListSection.Ranked), repository.firstMapsRequests)
    }

    @Test
    fun `an unknown playlist is not found`() = runTest {
        assertEquals(DataResult.Success(SampleData.beatMaps.size), repository.getPlaylistMapCount(playlist.id))
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getPlaylistMapCount(-1))
    }

    /** Показывает состояния загрузки, как экран: `asSnapshot` ошибку готовой страницы не замечает. */
    private class StatesPresenter<T : Any> : PagingDataPresenter<T>(mainContext = EmptyCoroutineContext) {
        override suspend fun presentPagingDataEvent(event: PagingDataEvent<T>) = Unit
    }
}
