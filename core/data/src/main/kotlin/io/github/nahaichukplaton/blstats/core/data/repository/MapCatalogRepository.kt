package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapCatalogDataSource
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject

/**
 * Каталог карт BeatLeader: списки, подборки Trending и избранные плейлисты. Данные одной карты для скоров и превью
 * отдаёт [MapRepository].
 *
 * Не кэшируется в Room: каталог большой, часто меняется и только читается. Ошибка страницы приходит в UI
 * как `LoadState.Error` с [DataErrorException] внутри.
 */
interface MapCatalogRepository {
    /** Карты раздела страницами. Выбранную сортировку хранит [ListPreferencesRepository], см. [mapListSort]. */
    fun observeMaps(
        section: MapListSection,
        sort: MapListSort = MapListSort.Newest,
        filter: MapListFilter = MapListFilter(),
    ): Flow<PagingData<BeatMap>>

    /** Первые [count] (1–100) новых карт раздела одним запросом: для обложек там, где весь список не нужен. */
    suspend fun getFirstMaps(section: MapListSection, count: Int): DataResult<List<BeatMap>>

    /** Карта со всеми сложностями по hash, регистр не важен. `NotFound`, если BeatLeader её не знает. */
    suspend fun getMap(hash: String): DataResult<BeatMap>

    /**
     * Первые карты подборки, не больше [count] (1–100). Период отсчитывается от текущего времени.
     * В [TrendingKind.BeatSaver] карт не больше 20.
     */
    suspend fun getTrending(kind: TrendingKind, count: Int = DEFAULT_TRENDING_COUNT): DataResult<List<TrendingMap>>

    /** Избранные плейлисты страницами, новые первыми. */
    fun observeFeaturedPlaylists(): Flow<PagingData<FeaturedPlaylist>>

    /**
     * Карты плейлиста страницами, для избранного и для события. Если сервер не нашёл плейлист (так бывает
     * у старых событий), первая страница завершается ошибкой `NotFound`.
     */
    fun observePlaylistMaps(playlistId: Int): Flow<PagingData<BeatMap>>

    /**
     * Сколько карт плейлиста знает BeatLeader, то есть длина [observePlaylistMaps]. С [FeaturedPlaylist.mapCount]
     * может не совпадать. Это отдельный запрос минимального размера.
     */
    suspend fun getPlaylistMapCount(playlistId: Int): DataResult<Int>

    companion object {
        const val DEFAULT_TRENDING_COUNT = 20
    }
}

internal class NetworkMapCatalogRepository @Inject constructor(
    private val network: MapCatalogDataSource,
    private val clock: Clock,
) : MapCatalogRepository {
    override fun observeMaps(
        section: MapListSection,
        sort: MapListSort,
        filter: MapListFilter,
    ): Flow<PagingData<BeatMap>> = networkPager(PAGE_SIZE, key = { it.id }) { page, count ->
        network.getMaps(section, sort, filter, page, count)
    }

    override suspend fun getFirstMaps(section: MapListSection, count: Int): DataResult<List<BeatMap>> =
        network.getMaps(section, MapListSort.Newest, MapListFilter(), page = 1, count = count).map { it.items }

    override suspend fun getMap(hash: String): DataResult<BeatMap> = network.getMap(hash)

    override suspend fun getTrending(kind: TrendingKind, count: Int): DataResult<List<TrendingMap>> =
        network.getTrending(kind, clock.instant(), count)

    override fun observeFeaturedPlaylists(): Flow<PagingData<FeaturedPlaylist>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getFeaturedPlaylists(page, count) }

    override fun observePlaylistMaps(playlistId: Int): Flow<PagingData<BeatMap>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getPlaylistMaps(playlistId, page, count) }

    override suspend fun getPlaylistMapCount(playlistId: Int): DataResult<Int> =
        network.getPlaylistMaps(playlistId, page = 1, count = 1).map { it.total }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
