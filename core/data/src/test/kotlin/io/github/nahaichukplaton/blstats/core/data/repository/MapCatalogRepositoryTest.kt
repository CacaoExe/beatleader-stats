package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.hours

class MapCatalogRepositoryTest {
    private val network = FakeMapCatalogDataSource()
    private val clock = MutableClock()
    private val repository: MapCatalogRepository = NetworkMapCatalogRepository(network, clock)

    @Test
    fun `maps are paged with the section, sort and filter`() = runTest {
        network.maps = (1..70).map(::testBeatMap)
        val filter = MapListFilter("love", starsFrom = 5.0, starsTo = 7.0)

        val maps = repository.observeMaps(MapListSection.Ranked, MapListSort.Stars, filter)
            .asSnapshot { scrollTo(index = 69) }

        assertEquals(network.maps, maps)
        assertEquals(
            (1..3).map { MapsRequest(MapListSection.Ranked, MapListSort.Stars, filter, it) },
            network.mapsRequests,
        )
    }

    @Test
    fun `the newest maps without a filter are the default`() = runTest {
        network.maps = listOf(testBeatMap(1))

        repository.observeMaps(MapListSection.All).asSnapshot()

        assertEquals(
            listOf(MapsRequest(MapListSection.All, MapListSort.Newest, MapListFilter(), page = 1)),
            network.mapsRequests,
        )
    }

    @Test
    fun `the first maps are the newest ones in a single request`() = runTest {
        network.maps = (1..70).map(::testBeatMap)

        val maps = repository.getFirstMaps(MapListSection.Curated, count = 3)

        assertEquals(DataResult.Success(network.maps.take(3)), maps)
        assertEquals(
            listOf(MapsRequest(MapListSection.Curated, MapListSort.Newest, MapListFilter(), page = 1)),
            network.mapsRequests,
        )
    }

    @Test
    fun `the first maps without a network are a failure`() = runTest {
        network.error = DataError.Network

        assertEquals(DataResult.Failure(DataError.Network), repository.getFirstMaps(MapListSection.All, count = 3))
    }

    @Test
    fun `a map is taken by its hash`() = runTest {
        network.maps = listOf(testBeatMap(1), testBeatMap(2))

        assertEquals(DataResult.Success(testBeatMap(2)), repository.getMap(testBeatMap(2).info.hash))
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getMap("nope"))
    }

    @Test
    fun `every trending request counts the period from the current time`() = runTest {
        network.maps = (1..5).map(::testBeatMap)
        val start = clock.instant()

        val first = repository.getTrending(TrendingKind.Today, count = 3)
        clock.advance(2.hours)
        repository.getTrending(TrendingKind.Week)

        assertEquals(DataResult.Success(network.maps.take(3).map(::testTrendingMap)), first)
        assertEquals(
            listOf(
                Triple(TrendingKind.Today, start, 3),
                Triple(TrendingKind.Week, start.plusSeconds(7200), MapCatalogRepository.DEFAULT_TRENDING_COUNT),
            ),
            network.trendingRequests,
        )
    }

    @Test
    fun `trending without a network is a failure`() = runTest {
        network.error = DataError.Network

        assertEquals(DataResult.Failure(DataError.Network), repository.getTrending(TrendingKind.BeatSaver))
    }

    @Test
    fun `featured playlists are paged`() = runTest {
        network.playlists = (1..77).map(::testPlaylist)

        val playlists = repository.observeFeaturedPlaylists().asSnapshot { scrollTo(index = 76) }

        assertEquals(network.playlists, playlists)
    }

    @Test
    fun `playlist maps are paged by the playlist id`() = runTest {
        network.playlistMaps[7] = (1..40).map(::testBeatMap)

        val maps = repository.observePlaylistMaps(7).asSnapshot { scrollTo(index = 39) }

        assertEquals(network.playlistMaps[7], maps)
        assertTrue(network.playlistRequests.all { it.key == "playlist:7" })
    }

    @Test
    fun `the playlist map count is a request of the smallest page`() = runTest {
        network.playlistMaps[7] = (1..40).map(::testBeatMap)

        assertEquals(DataResult.Success(40), repository.getPlaylistMapCount(7))
        assertEquals(listOf(PageRequest("playlist:7", page = 1, count = 1)), network.playlistRequests)
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getPlaylistMapCount(8))
    }

    @Test
    fun `the list of a missing playlist is a NotFound load error`() = runTest {
        val failure = runCatching { repository.observePlaylistMaps(8).asSnapshot() }.exceptionOrNull()

        assertEquals(DataError.NotFound, (failure as DataErrorException).error)
    }
}
