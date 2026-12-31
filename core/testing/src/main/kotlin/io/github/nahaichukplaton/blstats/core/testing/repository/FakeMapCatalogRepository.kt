package io.github.nahaichukplaton.blstats.core.testing.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * [MapCatalogRepository] в памяти: каждый список отдаётся одной страницей.
 *
 * Сервер фейк не повторяет: раздел, сортировка и фильтр список не меняют, их проверяют по [mapQueries].
 *
 * @param trending карты подборки.
 * @param playlistMaps карты по ID плейлиста; плейлист, которого тут нет, — `NotFound`.
 */
class FakeMapCatalogRepository(
    private val maps: List<BeatMap> = SampleData.beatMaps,
    private val playlists: List<FeaturedPlaylist> = SampleData.featuredPlaylists,
    private val trending: (TrendingKind) -> List<TrendingMap> = SampleData::trendingMaps,
    private val playlistMaps: Map<Int, List<BeatMap>> = SampleData.featuredPlaylists.associate { it.id to maps },
) : MapCatalogRepository {
    /** Запрос списка карт. */
    data class MapQuery(val section: MapListSection, val sort: MapListSort, val filter: MapListFilter)

    /** Пока задана, разовые запросы завершаются этой ошибкой, а списки, открытые заново, — ошибкой загрузки. */
    var error: DataError? = null

    /** Запросы при каждом вызове [observeMaps]. */
    val mapQueries = mutableListOf<MapQuery>()

    /** Разделы при каждом вызове [getFirstMaps]. */
    val firstMapsRequests = mutableListOf<MapListSection>()

    /** Подборки при каждом вызове [getTrending]. */
    val trendingRequests = mutableListOf<TrendingKind>()

    /** ID плейлистов при каждом вызове [observePlaylistMaps]. */
    val playlistRequests = mutableListOf<Int>()

    override fun observeMaps(
        section: MapListSection,
        sort: MapListSort,
        filter: MapListFilter,
    ): Flow<PagingData<BeatMap>> {
        mapQueries += MapQuery(section, sort, filter)
        return flow { emit(pageOf(maps, error)) }
    }

    override suspend fun getFirstMaps(section: MapListSection, count: Int): DataResult<List<BeatMap>> {
        firstMapsRequests += section
        return resultOf(maps.take(count))
    }

    override suspend fun getMap(hash: String): DataResult<BeatMap> =
        resultOf(maps.firstOrNull { it.info.hash.equals(hash, ignoreCase = true) })

    override suspend fun getTrending(kind: TrendingKind, count: Int): DataResult<List<TrendingMap>> {
        trendingRequests += kind
        return resultOf(trending(kind).take(count))
    }

    override fun observeFeaturedPlaylists(): Flow<PagingData<FeaturedPlaylist>> =
        flow { emit(pageOf(playlists, error)) }

    override fun observePlaylistMaps(playlistId: Int): Flow<PagingData<BeatMap>> {
        playlistRequests += playlistId
        val found = playlistMaps[playlistId]
        return flow { emit(pageOf(found.orEmpty(), error ?: DataError.NotFound.takeIf { found == null })) }
    }

    override suspend fun getPlaylistMapCount(playlistId: Int): DataResult<Int> =
        resultOf(playlistMaps[playlistId]?.size)

    private fun <T : Any> resultOf(data: T?): DataResult<T> {
        val failure = error ?: DataError.NotFound.takeIf { data == null }
        return if (failure != null) DataResult.Failure(failure) else DataResult.Success(checkNotNull(data))
    }
}
