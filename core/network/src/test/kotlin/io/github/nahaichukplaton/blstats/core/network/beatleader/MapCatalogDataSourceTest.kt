package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertFailure
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import io.github.nahaichukplaton.blstats.core.network.enqueueJson
import io.github.nahaichukplaton.blstats.core.network.fixture
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

class MapCatalogDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: MapCatalogDataSource
    private val now = Instant.ofEpochSecond(1_798_700_000)

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).mapCatalog
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun requestTarget(): String = server.takeRequest().url.run { encodedPath + "?" + (encodedQuery ?: "") }

    private suspend fun getMaps(
        section: MapListSection = MapListSection.All,
        sort: MapListSort = MapListSort.Newest,
        filter: MapListFilter = MapListFilter(),
    ) = dataSource.getMaps(section, sort, filter, page = 1, count = 30)

    /** Режимы и сложности по порядку, например `Standard/Hard Standard/Expert`. */
    private fun BeatMap.difficultyNames() =
        difficulties.joinToString(" ") { it.difficulty.mode + "/" + it.difficulty.difficulty }

    @Test
    fun `ranked maps carry the song and its difficulties`() = runTest {
        server.enqueueFixture("beatleader/maps_ranked.json")

        val page = getMaps(MapListSection.Ranked).assertSuccess()

        assertEquals("/maps?page=1&count=30&type=ranked&sortBy=timestamp&order=desc", requestTarget())
        assertEquals(1630, page.total)
        assertTrue(page.hasMore)
        assertEquals(listOf("4c007xxxx", "4ba98xxxxx"), page.items.map { it.id })
        val map = page.items.first()
        assertEquals("21188327b3132dc86520266314d2dafd6779b250", map.info.hash)
        assertEquals("Igallta", map.info.name)
        assertEquals("", map.info.subName)
        assertEquals("Se-U-Ra", map.info.author)
        assertEquals("Mapper 1", map.info.mapper)
        assertEquals("https://cdn.beatsaver.com/21188327b3132dc86520266314d2dafd6779b250.jpg", map.info.coverUrl)
        assertEquals(230.0, map.info.bpm)
        assertEquals(123.seconds, map.info.duration)
        assertEquals(Instant.ofEpochSecond(1_762_743_497), map.uploadedAt)
        val normal = map.difficulties.first()
        assertEquals("4c007xxxx31", normal.leaderboardId)
        assertEquals(Difficulty.Normal, normal.difficulty.difficulty)
        assertEquals("Standard", normal.difficulty.mode)
        assertEquals(4.6060987, normal.difficulty.stars!!, 1e-9)
        assertTrue(normal.difficulty.ranked)
        assertEquals(140, normal.attempts)
    }

    @Test
    fun `an unranked difficulty of a ranked map has no stars`() = runTest {
        server.enqueueFixture("beatleader/maps_ranked.json")

        val lawless = getMaps(MapListSection.Ranked).assertSuccess().items.first().difficulties.last()

        assertEquals("Lawless", lawless.difficulty.mode)
        assertNull(lawless.difficulty.stars)
        assertFalse(lawless.difficulty.ranked)
    }

    @Test
    fun `difficulties go from standard to other modes and from easy to hard`() = runTest {
        server.enqueueFixture("beatleader/maps_search.json")
        server.enqueueFixture("beatleader/maps_playlist.json")

        val standard = "Standard/Easy Standard/Normal Standard/Hard Standard/Expert Standard/ExpertPlus"
        assertEquals(
            "$standard Lightshow/ExpertPlus ReBeat_Standard/ExpertPlus Standard-PinkPlay_Controllable/Expert",
            getMaps().assertSuccess().items.single().difficultyNames(),
        )
        assertEquals(
            "$standard Lawless/ExpertPlus " +
                "NoArrows/Easy NoArrows/Normal NoArrows/Hard NoArrows/Expert NoArrows/ExpertPlus " +
                "ReBeat_Standard/Expert",
            getMaps().assertSuccess().items.last().difficultyNames(),
        )
    }

    @Test
    fun `sections differ by type and song status`() = runTest {
        val targets = MapListSection.entries.associateWith { section ->
            server.enqueueFixture("beatleader/maps_ranked.json")
            getMaps(section).assertSuccess()
            requestTarget()
        }

        assertEquals(
            mapOf(
                MapListSection.Ranked to "/maps?page=1&count=30&type=ranked&sortBy=timestamp&order=desc",
                MapListSection.Curated to "/maps?page=1&count=30&type=all&songStatus=6&sortBy=timestamp&order=desc",
                MapListSection.All to "/maps?page=1&count=30&type=all&sortBy=timestamp&order=desc",
            ),
            targets,
        )
    }

    @Test
    fun `every sort goes from the biggest except the name`() = runTest {
        val sorts = MapListSort.entries.associateWith { sort ->
            server.enqueueFixture("beatleader/maps_ranked.json")
            getMaps(sort = sort).assertSuccess()
            server.takeRequest().url.let { it.queryParameter("sortBy") to it.queryParameter("order") }
        }

        assertEquals(
            mapOf(
                MapListSort.Newest to ("timestamp" to "desc"),
                MapListSort.Stars to ("stars" to "desc"),
                MapListSort.Plays to ("playcount" to "desc"),
                MapListSort.Votes to ("voting" to "desc"),
                MapListSort.Duration to ("duration" to "desc"),
                MapListSort.Name to ("name" to "asc"),
            ),
            sorts,
        )
    }

    @Test
    fun `search is trimmed and goes together with the star range`() = runTest {
        server.enqueueFixture("beatleader/maps_search.json")

        getMaps(sort = MapListSort.Stars, filter = MapListFilter(" love & co ", starsFrom = 5.5, starsTo = 7.0))
            .assertSuccess()

        val url = server.takeRequest().url
        assertEquals("love & co", url.queryParameter("search"))
        assertEquals("5.5", url.queryParameter("stars_from"))
        assertEquals("7.0", url.queryParameter("stars_to"))
        assertEquals("stars", url.queryParameter("sortBy"))
    }

    @Test
    fun `a blank search and an open star range are not sent`() = runTest {
        server.enqueueFixture("beatleader/maps_search.json")

        getMaps(filter = MapListFilter("  ", starsFrom = 5.0)).assertSuccess()

        val url = server.takeRequest().url
        assertEquals(
            setOf("page", "count", "type", "sortBy", "order", "stars_from"),
            url.queryParameterNames,
        )
    }

    @Test
    fun `nothing found is an empty last page`() = runTest {
        server.enqueueFixture("beatleader/maps_empty.json")

        val page = getMaps(filter = MapListFilter("zzzz")).assertSuccess()

        assertEquals(emptyList<BeatMap>(), page.items)
        assertEquals(0, page.total)
        assertFalse(page.hasMore)
    }

    @Test
    fun `broken maps and difficulties are skipped`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 6, "page": 1, "total": 6}, "data": [
              {"id": null, "hash": "h1", "name": "No id"},
              {"id": "b", "hash": null, "name": "No hash"},
              {"id": "c", "hash": "h3", "name": "Wrong type", "bpm": "fast"},
              null,
              "text",
              {"id": "ok", "hash": "h6", "name": "Good", "difficulties": [
                {"leaderboardId": null, "value": 1, "modeName": "Standard"},
                {"leaderboardId": "x", "value": 42, "modeName": "Standard"},
                {"leaderboardId": "y", "value": "hard", "modeName": "Standard"},
                {"leaderboardId": "ok5", "value": 5, "modeName": "Standard", "attempts": 7}
              ]}
            ]}""",
        )

        val page = getMaps().assertSuccess()

        assertEquals(listOf("ok"), page.items.map { it.id })
        assertEquals(listOf("ok5"), page.items.single().difficulties.map { it.leaderboardId })
        assertEquals(6, page.total)
    }

    @Test
    fun `a map without difficulties stays in the list`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 1, "page": 1, "total": 1}, "data": [
              {"id": "a", "hash": "h", "name": "n", "difficulties": null}]}""",
        )

        assertEquals("", getMaps().assertSuccess().items.single().difficultyNames())
    }

    @Test
    fun `http 404 and a lost connection are failures`() = runTest {
        server.enqueueEmpty(404)
        assertEquals(DataError.NotFound, getMaps().assertFailure())

        server.enqueueJson("not json")
        assertInstanceOf(DataError.Unknown::class.java, getMaps().assertFailure())

        server.close()
        assertEquals(DataError.Network, getMaps().assertFailure())
    }

    @Test
    fun `a map is found by its hash in any case with a single request`() = runTest {
        server.enqueueFixture("beatleader/maps_ranked.json")

        val map = dataSource.getMap(UPPER_CASE_HASH).assertSuccess()

        assertEquals("/maps?page=1&count=100&type=all&search=$UPPER_CASE_HASH", requestTarget())
        assertEquals("4ba98xxxxx", map.id)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an unknown hash is not found and is not looked for among the game maps`() = runTest {
        server.enqueueFixture("beatleader/maps_empty.json")

        assertEquals(DataError.NotFound, dataSource.getMap("0".repeat(40)).assertFailure())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a game map is missed among all maps and found among the ost ones`() = runTest {
        // Как у сервера: по слову вроде Ghost общий поиск отдаёт сотню чужих карт, а нужной среди них нет.
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val isOst = request.url.queryParameter("type") == "ost"
                val body = fixture("beatleader/" + if (isOst) "maps_trending_today.json" else "maps_ranked.json")
                return MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()
            }
        }

        assertEquals("BeatSaber", dataSource.getMap("beatsaber").assertSuccess().id)
        assertEquals("/maps?page=1&count=100&type=ost&search=beatsaber", requestTarget())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `an unusual hash that is not in the game is looked for among all maps`() = runTest {
        server.enqueueFixture("beatleader/maps_empty.json")
        server.enqueueFixture("beatleader/maps_trending_today.json")

        assertEquals("BeatSaber", dataSource.getMap("BeatSaber").assertSuccess().id)
        assertEquals("ost", server.takeRequest().url.queryParameter("type"))
        assertEquals("all", server.takeRequest().url.queryParameter("type"))
    }

    @Test
    fun `a word that no map has as its hash is not found`() = runTest {
        server.enqueueFixture("beatleader/maps_ranked.json")
        server.enqueueFixture("beatleader/maps_ranked.json")

        assertEquals(DataError.NotFound, dataSource.getMap("Ghost").assertFailure())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a failed search among the game maps is not repeated`() = runTest {
        server.enqueueEmpty(500)

        assertInstanceOf(DataError.Unknown::class.java, dataSource.getMap("Ghost").assertFailure())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `trending collections differ by period and sort`() = runTest {
        val targets = (TrendingKind.entries - TrendingKind.BeatSaver).associateWith { kind ->
            server.enqueueFixture("beatleader/maps_trending_today.json")
            dataSource.getTrending(kind, now, count = 10).assertSuccess()
            requestTarget()
        }

        val common = "/maps?page=1&count=10&type=all&allTypes=0&allRequirements=0&duration_from=40"
        assertEquals(
            mapOf(
                TrendingKind.Today to "$common&date_from=1798613600&date_range=score&sortBy=playcount&order=desc",
                TrendingKind.Week to "$common&date_from=1798095200&date_range=score&sortBy=playcount&order=desc",
                TrendingKind.TopVoted to "$common&date_from=1796108000&date_range=upload&sortBy=voting&order=desc",
                TrendingKind.NewPopular to "$common&date_from=1798095200&date_range=upload&sortBy=playcount&order=desc",
            ),
            targets,
        )
    }

    @Test
    fun `an ost map has stars but is not ranked`() = runTest {
        server.enqueueFixture("beatleader/maps_trending_today.json")

        val maps = dataSource.getTrending(TrendingKind.Today, now, count = 10).assertSuccess()

        val ost = maps.last().map
        assertEquals("BeatSaber", ost.id)
        assertEquals(110.49215419501134.seconds, ost.info.duration)
        val easy = ost.difficulties.first().difficulty
        assertEquals(1.9391435, easy.stars!!, 1e-9)
        assertFalse(easy.ranked)
    }

    @Test
    fun `beatsaver trending has its own path and ignores the foreign total`() = runTest {
        server.enqueueFixture("beatleader/maps_trending_beatsaver.json")
        server.enqueueFixture("beatleader/maps_trending_beatsaver.json")

        val all = dataSource.getTrending(TrendingKind.BeatSaver, now, count = 10).assertSuccess()
        val two = dataSource.getTrending(TrendingKind.BeatSaver, now, count = 2).assertSuccess()

        assertEquals("/maps/trending/beatsaver?", requestTarget())
        assertEquals(listOf("56b29", "56a6e", "56c93"), all.map { it.map.id })
        assertEquals(listOf("56b29", "56a6e"), two.map { it.map.id })
    }

    @Test
    fun `plays are the sum over all difficulties where the server counts them`() = runTest {
        val plays = TrendingKind.entries.associateWith { kind ->
            server.enqueueFixture("beatleader/maps_trending_today.json")
            dataSource.getTrending(kind, now, count = 10).assertSuccess().map { it.plays }
        }

        assertEquals(
            mapOf(
                TrendingKind.Today to listOf(50, 43),
                TrendingKind.Week to listOf(50, 43),
                TrendingKind.TopVoted to listOf(null, null),
                TrendingKind.NewPopular to listOf(50, 43),
                TrendingKind.BeatSaver to listOf(null, null),
            ),
            plays,
        )
    }

    @Test
    fun `plays count unusual modes and difficulties missing from the map`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 1, "page": 1, "total": 1}, "data": [
              {"id": "a", "hash": "h", "name": "n", "difficulties": [
                {"leaderboardId": "1", "value": 9, "modeName": "Standard", "plays": 5},
                {"leaderboardId": "2", "value": 9, "modeName": "Standard-PinkPlay_Controllable", "plays": 3},
                {"leaderboardId": "3", "value": 42, "modeName": "Standard", "plays": 2}
              ]}]}""",
        )

        val map = dataSource.getTrending(TrendingKind.Today, now, count = 10).assertSuccess().single()

        assertEquals(10, map.plays)
        assertEquals(2, map.map.difficulties.size)
    }

    @Test
    fun `upvotes come only with the beatsaver collection`() = runTest {
        val upvotes = TrendingKind.entries.associateWith { kind ->
            server.enqueueFixture("beatleader/maps_trending_beatsaver.json")
            dataSource.getTrending(kind, now, count = 10).assertSuccess().map { it.upvotes }
        }

        assertEquals(listOf(100, 62, 41), upvotes[TrendingKind.BeatSaver])
        (TrendingKind.entries - TrendingKind.BeatSaver).forEach { assertEquals(listOf(null, null, null), upvotes[it]) }
    }

    @Test
    fun `featured playlists take the id from the link`() = runTest {
        server.enqueueFixture("beatleader/playlists_featured.json")

        val page = dataSource.getFeaturedPlaylists(page = 1, count = 2).assertSuccess()

        assertEquals("/playlists/featured/paged?page=1&count=2", requestTarget())
        assertEquals(77, page.total)
        assertTrue(page.hasMore)
        val playlist = page.items.first()
        assertEquals(106443, playlist.id)
        assertEquals("RSIH", playlist.title)
        assertTrue(playlist.description.startsWith("Vivify Zeds Dead"))
        assertEquals("https://cdn.assets.beatleader.com/106443-featured.webp", playlist.coverUrl)
        assertEquals(9, playlist.mapCount)
        assertEquals("TVMG", playlist.owner)
        assertEquals("https://cdn.assets.beatleader.com/tvmg_logo_small.png", playlist.ownerAvatarUrl)
        assertEquals("https://youtu.be/xrBnQ9m7Pe4", playlist.ownerUrl)
    }

    @Test
    fun `playlists with an unclear link are skipped`() = runTest {
        val links = listOf(
            "\"https://beatleader.com/playlist/12/\"" to 12,
            "\"https://beatleader.com/playlist/13?ref=home\"" to 13,
            "\"https://beatleader.com/playlist/oneclick\"" to null,
            "\"https://beatleader.com/playlist/0\"" to null,
            "\"https://beatleader.com/playlist/99999999999999\"" to null,
            "\"https://example.com/watch/14\"" to null,
            "\"\"" to null,
            "null" to null,
        )
        val data = links.joinToString { (link, _) -> """{"id": 1, "playlistLink": $link, "title": "t"}""" }
        server.enqueueJson("""{"metadata": {"itemsPerPage": 9, "page": 1, "total": 9}, "data": [$data]}""")

        val page = dataSource.getFeaturedPlaylists(page = 1, count = 9).assertSuccess()

        assertEquals(links.mapNotNull { it.second }, page.items.map { it.id })
    }

    @Test
    fun `playlist maps are asked by the playlist id`() = runTest {
        server.enqueueFixture("beatleader/maps_playlist.json")

        val page = dataSource.getPlaylistMaps(106443, page = 1, count = 20).assertSuccess()

        assertEquals("/maps?page=1&count=20&type=all&playlistIds=106443", requestTarget())
        assertEquals(8, page.total)
        assertEquals(listOf("51304", "512ae"), page.items.map { it.id })
    }

    @Test
    fun `the whole catalogue instead of an unknown playlist is NotFound`() = runTest {
        // Одинаково для первой страницы, следующих и запроса одной карты ради total.
        listOf(1 to 30, 2 to 30, 1 to 1).forEach { (page, count) ->
            server.enqueueFixture("beatleader/maps_unknown_playlist.json")
            assertEquals(DataError.NotFound, dataSource.getPlaylistMaps(33, page, count).assertFailure())
        }
    }

    @Test
    fun `a playlist is real up to the catalogue threshold`() = runTest {
        fun body(total: Int) = """{"metadata": {"itemsPerPage": 1, "page": 1, "total": $total},
            "data": [{"id": "a", "hash": "h", "name": "n"}]}"""
        // Самый большой плейлист на 2026-12-31 — 162 карты, запас до порога огромный.
        listOf(0, 162, 49_999).forEach { total ->
            server.enqueueJson(body(total))
            assertEquals(total, dataSource.getPlaylistMaps(7, page = 1, count = 1).assertSuccess().total)
        }
        server.enqueueJson(body(50_000))
        assertEquals(DataError.NotFound, dataSource.getPlaylistMaps(7, page = 1, count = 1).assertFailure())
    }

    @Test
    fun `the catalogue itself is not mistaken for a missing playlist`() = runTest {
        server.enqueueFixture("beatleader/maps_unknown_playlist.json")

        assertEquals(133_529, getMaps(MapListSection.All).assertSuccess().total)
    }

    private companion object {
        const val UPPER_CASE_HASH = "CB4DC20E7547F61193F6CD05BADA9CCA3AD74609"
    }
}
