package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.http.apiCall
import java.time.Instant
import java.time.Duration as JavaDuration

/**
 * Каталог карт BeatLeader и избранные плейлисты. Исключений не бросает. `page` с 1, `count` — 1–100.
 * Запись, которую не удалось разобрать, пропускается, остальная страница остаётся.
 */
interface MapCatalogDataSource {
    suspend fun getMaps(
        section: MapListSection,
        sort: MapListSort,
        filter: MapListFilter,
        page: Int,
        count: Int,
    ): DataResult<Page<BeatMap>>

    /** Карта по hash, регистр не важен. `NotFound`, если BeatLeader её не знает. */
    suspend fun getMap(hash: String): DataResult<BeatMap>

    /** Первые [count] карт подборки. Период подборки отсчитывается от [now]. */
    suspend fun getTrending(kind: TrendingKind, now: Instant, count: Int): DataResult<List<TrendingMap>>

    suspend fun getFeaturedPlaylists(page: Int, count: Int): DataResult<Page<FeaturedPlaylist>>

    /** Карты плейлиста, которые знает BeatLeader. `NotFound`, если сервер не нашёл сам плейлист. */
    suspend fun getPlaylistMaps(playlistId: Int, page: Int, count: Int): DataResult<Page<BeatMap>>
}

internal class RetrofitMapCatalogDataSource(private val api: BeatLeaderMapsApi) : MapCatalogDataSource {
    override suspend fun getMaps(
        section: MapListSection,
        sort: MapListSort,
        filter: MapListFilter,
        page: Int,
        count: Int,
    ): DataResult<Page<BeatMap>> = getPage(
        page,
        count,
        buildMap {
            putAll(section.query)
            put("sortBy", sort.sortBy)
            put("order", if (sort == MapListSort.Name) "asc" else "desc")
            filter.search.trim().takeIf(String::isNotEmpty)?.let { put("search", it) }
            filter.starsFrom?.let { put("stars_from", it.toString()) }
            filter.starsTo?.let { put("stars_to", it.toString()) }
        },
    )

    // Отдельного запроса карты с лидербордами и числом попыток нет, но поиск находит её и по hash.
    override suspend fun getMap(hash: String): DataResult<BeatMap> {
        if (SHA1.matches(hash)) return findByHash(hash, type = "all")
        // У карт из игры вместо hash имя, часто обычное слово: общий поиск по нему отдаёт сотни чужих карт без нужной.
        val gameMap = findByHash(hash, type = "ost")
        return if (gameMap == DataResult.Failure(DataError.NotFound)) findByHash(hash, type = "all") else gameMap
    }

    private suspend fun findByHash(hash: String, type: String): DataResult<BeatMap> =
        when (val result = getPage(1, HASH_SEARCH_COUNT, mapOf("type" to type, "search" to hash))) {
            is DataResult.Failure -> result
            is DataResult.Success ->
                result.data.items.firstOrNull { it.info.hash.equals(hash, ignoreCase = true) }
                    ?.let { DataResult.Success(it) }
                    ?: DataResult.Failure(DataError.NotFound)
        }

    override suspend fun getTrending(kind: TrendingKind, now: Instant, count: Int): DataResult<List<TrendingMap>> {
        val size = count.coercePageSize()
        val query = kind.query(now)
        val maps = apiCall { if (query == null) api.getBeatSaverTrending() else api.getMaps(1, size, query) }
        return maps.map { dto -> dto.data.mapNotNull { it.toTrendingMapOrNull(kind) }.take(size) }
    }

    override suspend fun getFeaturedPlaylists(page: Int, count: Int): DataResult<Page<FeaturedPlaylist>> =
        apiCall { api.getFeaturedPlaylists(page, count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toModelOrNull() }) }

    override suspend fun getPlaylistMaps(playlistId: Int, page: Int, count: Int): DataResult<Page<BeatMap>> {
        val result = getPage(page, count, mapOf("type" to "all", "playlistIds" to playlistId.toString()))
        val isWholeCatalogue = result is DataResult.Success && result.data.total >= WHOLE_CATALOGUE_SIZE
        return if (isWholeCatalogue) DataResult.Failure(DataError.NotFound) else result
    }

    private suspend fun getPage(page: Int, count: Int, filters: Map<String, String>): DataResult<Page<BeatMap>> =
        apiCall { api.getMaps(page, count.coercePageSize(), filters) }
            .map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toModelOrNull() }) }

    private val MapListSection.query: Map<String, String>
        get() = when (this) {
            MapListSection.Ranked -> mapOf("type" to "ranked")
            MapListSection.Curated -> mapOf("type" to "all", "songStatus" to "6")
            MapListSection.All -> mapOf("type" to "all")
        }

    private val MapListSort.sortBy: String
        get() = when (this) {
            MapListSort.Newest -> "timestamp"
            MapListSort.Stars -> "stars"
            MapListSort.Plays -> "playcount"
            MapListSort.Votes -> "voting"
            MapListSort.Duration -> "duration"
            MapListSort.Name -> "name"
        }

    /** `null` у [TrendingKind.BeatSaver]: у него свой путь без параметров. */
    private fun TrendingKind.query(now: Instant): Map<String, String>? = when (this) {
        TrendingKind.Today -> trendingQuery(now, days = 1, dateRange = "score", sortBy = "playcount")
        TrendingKind.Week -> trendingQuery(now, days = 7, dateRange = "score", sortBy = "playcount")
        TrendingKind.TopVoted -> trendingQuery(now, days = 30, dateRange = "upload", sortBy = "voting")
        TrendingKind.NewPopular -> trendingQuery(now, days = 7, dateRange = "upload", sortBy = "playcount")
        TrendingKind.BeatSaver -> null
    }

    /** [dateRange]: `score` — считать скоры за период, `upload` — брать карты, загруженные за период. */
    private fun trendingQuery(now: Instant, days: Long, dateRange: String, sortBy: String): Map<String, String> = mapOf(
        "type" to "all",
        "allTypes" to "0",
        "allRequirements" to "0",
        "duration_from" to MIN_TRENDING_SECONDS.toString(),
        "date_from" to now.minus(JavaDuration.ofDays(days)).epochSecond.toString(),
        "date_range" to dateRange,
        "sortBy" to sortBy,
        "order" to "desc",
    )

    private companion object {
        /** Как на сайте: короткие карты в подборки не попадают. */
        const val MIN_TRENDING_SECONDS = 40

        /** Hash обычной карты. Ни у одной из 73 карт из игры он так не выглядит. */
        val SHA1 = Regex("[0-9a-fA-F]{40}")

        /**
         * Обычный hash находит одну карту. По имени карты из игры поиск отдаёт и другие, у которых это слово
         * в названии, поэтому берём страницу целиком и ищем точное совпадение.
         */
        const val HASH_SEARCH_COUNT = BeatLeaderDataSource.MAX_PAGE_SIZE

        /**
         * Не найдя плейлист, сервер не отвечает ошибкой, а отдаёт весь каталог: 133 529 карт на 2026-12-31.
         * Каталог только растёт, а настоящие плейлисты меньше на порядки: в самом большом из избранных и у событий
         * 162 карты.
         */
        const val WHOLE_CATALOGUE_SIZE = 50_000
    }
}
