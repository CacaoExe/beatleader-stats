package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.beatleader.EventDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapCatalogDataSource
import java.time.Instant

/** Запрос списка карт, который дошёл до сети. */
internal data class MapsRequest(
    val section: MapListSection,
    val sort: MapListSort,
    val filter: MapListFilter,
    val page: Int,
)

/** Каталог из [maps] с постраничной выдачей, как у сервера. Нет плейлиста в [playlistMaps] — `NotFound`. */
internal class FakeMapCatalogDataSource : MapCatalogDataSource {
    var maps: List<BeatMap> = emptyList()
    var playlists: List<FeaturedPlaylist> = emptyList()
    val playlistMaps = mutableMapOf<Int, List<BeatMap>>()
    val mapsRequests = mutableListOf<MapsRequest>()
    val playlistRequests = mutableListOf<PageRequest>()
    val trendingRequests = mutableListOf<Triple<TrendingKind, Instant, Int>>()

    /** Если задана, все запросы завершаются этой ошибкой. */
    var error: DataError? = null

    override suspend fun getMaps(
        section: MapListSection,
        sort: MapListSort,
        filter: MapListFilter,
        page: Int,
        count: Int,
    ): DataResult<Page<BeatMap>> {
        mapsRequests += MapsRequest(section, sort, filter, page)
        return pageOrError(maps, page, count)
    }

    override suspend fun getMap(hash: String): DataResult<BeatMap> =
        error?.let { DataResult.Failure(it) }
            ?: maps.firstOrNull { it.info.hash == hash }?.let { DataResult.Success(it) }
            ?: DataResult.Failure(DataError.NotFound)

    override suspend fun getTrending(kind: TrendingKind, now: Instant, count: Int): DataResult<List<TrendingMap>> {
        trendingRequests += Triple(kind, now, count)
        return error?.let { DataResult.Failure(it) } ?: DataResult.Success(maps.take(count).map(::testTrendingMap))
    }

    override suspend fun getFeaturedPlaylists(page: Int, count: Int): DataResult<Page<FeaturedPlaylist>> =
        pageOrError(playlists, page, count)

    override suspend fun getPlaylistMaps(playlistId: Int, page: Int, count: Int): DataResult<Page<BeatMap>> {
        playlistRequests += PageRequest("playlist:$playlistId", page, count)
        val all = playlistMaps[playlistId] ?: return DataResult.Failure(error ?: DataError.NotFound)
        return pageOrError(all, page, count)
    }

    private fun <T> pageOrError(all: List<T>, page: Int, count: Int): DataResult<Page<T>> =
        error?.let { DataResult.Failure(it) } ?: DataResult.Success(all.toPage(page, count))
}

internal class FakeEventDataSource : EventDataSource {
    var events: List<BeatLeaderEvent> = emptyList()
    val participants = mutableMapOf<Int, List<EventParticipant>>()

    override suspend fun getEvents(page: Int, count: Int): DataResult<Page<BeatLeaderEvent>> =
        DataResult.Success(events.toPage(page, count))

    override suspend fun getParticipants(eventId: Int, page: Int, count: Int): DataResult<Page<EventParticipant>> =
        DataResult.Success(participants[eventId].orEmpty().toPage(page, count))
}

private fun <T> List<T>.toPage(page: Int, count: Int): Page<T> =
    Page(drop((page - 1) * count).take(count), page, count, size)

internal fun testBeatMap(index: Int) = BeatMap(
    id = "map$index",
    info = testMap("%040d".format(index)),
    uploadedAt = Instant.ofEpochSecond(1_790_000_000L + index),
    difficulties = listOf(BeatMapDifficulty("lb$index", testDifficulty, attempts = index)),
)

internal fun testTrendingMap(map: BeatMap) = TrendingMap(map, plays = 50, upvotes = null)

internal fun testPlaylist(id: Int) = FeaturedPlaylist(
    id = id,
    title = "Playlist $id",
    description = "",
    coverUrl = null,
    mapCount = 9,
    owner = "Owner",
    ownerAvatarUrl = null,
    ownerUrl = null,
)

internal fun testEvent(id: Int) = BeatLeaderEvent(
    id = id,
    name = "Event $id",
    description = "",
    imageUrl = null,
    endsAt = Instant.ofEpochSecond(1_790_000_000),
    playlistId = id,
    scoreUnit = EventScoreUnit.Pp,
    playerCount = 10,
    leader = null,
)

internal fun testParticipant(rank: Int) = EventParticipant(
    id = "p$rank",
    name = "Player $rank",
    avatarUrl = null,
    country = "FR",
    score = 1000.0 - rank,
    rank = rank,
    countryRank = rank,
)
