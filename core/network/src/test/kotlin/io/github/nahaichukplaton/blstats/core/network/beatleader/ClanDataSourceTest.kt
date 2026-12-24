package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertFailure
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import io.github.nahaichukplaton.blstats.core.network.enqueueJson
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ClanDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: ClanDataSource

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).clans
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun requestTarget(): String = server.takeRequest().url.run { encodedPath + "?" + (encodedQuery ?: "") }

    /** `sortBy` и `order` запроса. */
    private fun sortOf(url: HttpUrl) = url.queryParameter("sortBy") to url.queryParameter("order")

    @Test
    fun `clan ranking maps the summary fields`() = runTest {
        server.enqueueFixture("beatleader/clans.json")

        val page = dataSource.getClans(ClanSort.Captured, page = 1, count = 3).assertSuccess()

        assertEquals("/clans?page=1&count=3&sortBy=captures&order=desc", requestTarget())
        assertEquals(1, page.page)
        assertEquals(2539, page.total)
        assertEquals(3, page.items.size)
        assertTrue(page.hasMore)
        val top = page.items.first()
        assertEquals(461, top.id)
        assertEquals("LUCK", top.tag)
        assertEquals("Beat Saber Addicts 🍀", top.name)
        assertEquals("#47ffaf", top.color)
        assertEquals("https://cdn.assets.beatleader.com/LUCKclan.png", top.iconUrl)
        assertEquals(1, top.rank)
        assertEquals(514072.12, top.pp, 1e-6)
        assertEquals(237, top.playersCount)
        assertEquals(0.9370502, top.averageAccuracy, 1e-9)
        assertEquals(2157, top.capturedMapsCount)
        assertEquals(0.5415516, top.rankedPoolPercentCaptured, 1e-9)
        assertEquals(1120.8312, top.averageRank, 1e-9)
    }

    @Test
    fun `clan details come from the container and add the description`() = runTest {
        server.enqueueFixture("beatleader/clan_catt.json")

        val details = dataSource.getClan("CATT").assertSuccess()

        // Только контейнер нужен, поэтому участников просим по одному.
        assertEquals("/clan/CATT?page=1&count=1", requestTarget())
        assertEquals("CATT", details.summary.tag)
        assertEquals(256, details.summary.playersCount)
        assertEquals(3, details.summary.rank)
        assertEquals("Like cats? then this clan is for you. Cat enthusiasts ", details.description)
    }

    @Test
    fun `clan members are players of the data array`() = runTest {
        server.enqueueFixture("beatleader/clan_catt.json")

        val page = dataSource.getClanMembers("CATT", ClanMemberSort.Pp, page = 1, count = 2).assertSuccess()

        assertEquals("/clan/CATT?page=1&count=2&sortBy=pp&order=desc", requestTarget())
        assertEquals(256, page.total)
        assertEquals(listOf("blobby56879", "Orbit"), page.items.map { it.name })
        assertEquals(4, page.items.first().rank)
        assertEquals("FR", page.items.first().country)
        assertEquals("323214", page.items.last().id)
    }

    @Test
    fun `clan maps carry the clan result and the map`() = runTest {
        server.enqueueFixture("beatleader/clan_catt_maps.json")

        val page = dataSource.getClanMaps("CATT", ClanMapSort.CapturedFirst, page = 1, count = 2).assertSuccess()

        assertEquals("/clan/CATT/maps?page=1&count=2&sortBy=rank&order=asc", requestTarget())
        assertEquals(3753, page.total)
        val first = page.items.first()
        assertEquals("f58391", first.leaderboardId)
        assertEquals("Ludicrous Speed", first.map.name)
        assertEquals("https://eu.cdn.beatsaver.com/6254580c9ab17f367298e7a7b78986fb58d2a1c8.jpg", first.map.coverUrl)
        assertEquals(Difficulty.ExpertPlus, first.difficulty.difficulty)
        assertEquals(13.028301, first.difficulty.stars!!, 1e-6)
        assertEquals(1, first.rank)
        assertEquals(ClanMapPp.Total(3261.6506), first.pp)
        assertEquals(0.843283, first.averageAccuracy, 1e-9)
    }

    @Test
    fun `clan map items without a recognised difficulty are skipped`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 2, "page": 1, "total": 2}, "data": [
              {"id": 1, "rank": 1, "pp": 1.0, "leaderboardId": "a",
               "leaderboard": {"id": "a", "song": {"hash": "h", "name": "n"}, "difficulty": {"value": 99, "modeName": "Standard"}}},
              {"id": 2, "rank": 2, "pp": 2.0, "leaderboardId": "b",
               "leaderboard": {"id": "b", "song": {"hash": "h2", "name": "n2"}, "difficulty": {"value": 9, "modeName": "Standard"}}}
            ]}""",
        )

        val items = dataSource.getClanMaps("X", ClanMapSort.CapturedFirst, 1, 2).assertSuccess().items

        assertEquals(listOf("b"), items.map { it.leaderboardId })
    }

    @Test
    fun `a clan tag with special characters is escaped in the path`() = runTest {
        server.enqueueFixture("beatleader/clan_catt.json")

        dataSource.getClanMembers("A B/c", ClanMemberSort.Pp, page = 1, count = 2).assertSuccess()

        assertEquals("/clan/A%20B%2Fc?page=1&count=2&sortBy=pp&order=desc", requestTarget())
    }

    @Test
    fun `every ranking sort asks for the best clans first`() = runTest {
        val queries = ClanSort.entries.associateWith { sort ->
            server.enqueueFixture("beatleader/clans.json")
            dataSource.getClans(sort, page = 1, count = 3).assertSuccess()
            sortOf(server.takeRequest().url)
        }

        assertEquals(
            mapOf(
                ClanSort.Captured to ("captures" to "desc"),
                ClanSort.Pp to ("pp" to "desc"),
                ClanSort.Accuracy to ("acc" to "desc"),
                ClanSort.Players to ("count" to "desc"),
                ClanSort.AverageRank to ("rank" to "desc"),
            ),
            queries,
        )
    }

    @Test
    fun `clan search is trimmed and keeps the sort`() = runTest {
        server.enqueueFixture("beatleader/clans.json")

        dataSource.getClans(ClanSort.Pp, page = 2, count = 3, search = " cat & co ").assertSuccess()

        val url = server.takeRequest().url
        assertEquals("cat & co", url.queryParameter("search"))
        assertEquals("pp" to "desc", sortOf(url))
        assertEquals("2", url.queryParameter("page"))
    }

    @Test
    fun `a blank clan search is not sent`() = runTest {
        server.enqueueFixture("beatleader/clans.json")

        dataSource.getClans(ClanSort.Captured, page = 1, count = 3, search = "  ").assertSuccess()

        assertFalse("search" in server.takeRequest().url.queryParameterNames)
    }

    @Test
    fun `members can be sorted by accuracy`() = runTest {
        server.enqueueFixture("beatleader/clan_catt.json")

        dataSource.getClanMembers("CATT", ClanMemberSort.Accuracy, page = 1, count = 2).assertSuccess()

        assertEquals("acc" to "desc", sortOf(server.takeRequest().url))
    }

    @Test
    fun `maps that are easiest to lose carry the lead`() = runTest {
        server.enqueueFixture("beatleader/clan_catt_maps_to_hold.json")

        val page = dataSource.getClanMaps("CATT", ClanMapSort.EasiestToLose, page = 1, count = 2).assertSuccess()

        assertEquals("tohold" to null, sortOf(server.takeRequest().url))
        assertEquals(207, page.total)
        assertEquals(listOf(ClanMapPp.Lead(1.5620117), ClanMapPp.Lead(1.9680176)), page.items.map { it.pp })
        assertTrue(page.items.all { it.isCaptured })
    }

    @Test
    fun `maps that are easiest to capture carry the deficit without a sign`() = runTest {
        server.enqueueFixture("beatleader/clan_catt_maps_to_conquer.json")

        val page = dataSource.getClanMaps("CATT", ClanMapSort.EasiestToCapture, page = 1, count = 2).assertSuccess()

        assertEquals("toconquer" to null, sortOf(server.takeRequest().url))
        assertEquals(listOf(ClanMapPp.Deficit(0.42114258), ClanMapPp.Deficit(1.1154785)), page.items.map { it.pp })
        assertTrue(page.items.none { it.isCaptured })
    }

    @Test
    fun `history goes from old to new`() = runTest {
        server.enqueueFixture("beatleader/clan_catt_history.json")

        val history = dataSource.getClanHistory(clanId = 57340, count = 3).assertSuccess()

        assertEquals("/clan/57340/history?count=3", requestTarget())
        assertEquals(listOf(1797811385L, 1797984249L, 1798070537L), history.map { it.timestamp.epochSecond })
        val first = history.first()
        assertEquals(483219.66, first.pp, 1e-6)
        assertEquals(209, first.capturedMapsCount)
        assertEquals(0.052420367, first.rankedPoolPercentCaptured, 1e-9)
    }

    @Test
    fun `history of a clan without captures is kept`() = runTest {
        server.enqueueFixture("beatleader/clan_19_history.json")

        val history = dataSource.getClanHistory(clanId = 19, count = 3).assertSuccess()

        assertEquals(listOf(89841.91, 89842.08, 89842.08), history.map { it.pp })
        assertEquals(listOf(0, 0, 0), history.map { it.capturedMapsCount })
    }

    @Test
    fun `history of an unknown clan is empty`() = runTest {
        server.enqueueFixture("beatleader/clan_history_unknown_clan.json")

        assertTrue(dataSource.getClanHistory(clanId = 999, count = 3).assertSuccess().isEmpty())
    }

    @Test
    fun `a zero history point with a clan id is dropped`() = runTest {
        server.enqueueJson(
            """[{"timestamp": 200, "clanId": 5, "pp": 10.0, "playersCount": 1},
                {"timestamp": 100, "clanId": 5, "pp": 0, "playersCount": 0, "captureLeaderboardsCount": 0}]""",
        )

        val history = dataSource.getClanHistory(clanId = 5, count = 2).assertSuccess()

        assertEquals(listOf(200L), history.map { it.timestamp.epochSecond })
    }

    @Test
    fun `a history point without a timestamp is skipped`() = runTest {
        server.enqueueJson(
            """[{"timestamp": 200, "clanId": 5, "pp": 10.0}, {"timestamp": null, "clanId": 5, "pp": 9.0},
                {"clanId": 5, "pp": 8.0}]""",
        )

        val history = dataSource.getClanHistory(clanId = 5, count = 3).assertSuccess()

        assertEquals(listOf(200L), history.map { it.timestamp.epochSecond })
    }

    @Test
    fun `an unknown clan is NotFound`() = runTest {
        server.enqueueEmpty(404)

        assertEquals(DataError.NotFound, dataSource.getClan("ZZZZ").assertFailure())
    }

    @Test
    fun `a clan response without a container is Unknown`() = runTest {
        server.enqueueJson("""{"metadata": {"itemsPerPage": 1, "page": 1, "total": 0}, "data": []}""")

        assertInstanceOf(DataError.Unknown::class.java, dataSource.getClan("X").assertFailure())
    }

    @Test
    fun `clan without optional fields uses defaults`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 1, "page": 1, "total": 1}, "data": [],
              "container": {"id": 1, "tag": "T", "name": "N"}}""",
        )

        val details = dataSource.getClan("T").assertSuccess()

        assertNull(details.summary.color)
        assertNull(details.summary.iconUrl)
        assertEquals("", details.description)
        assertEquals(0, details.summary.playersCount)
    }
}
