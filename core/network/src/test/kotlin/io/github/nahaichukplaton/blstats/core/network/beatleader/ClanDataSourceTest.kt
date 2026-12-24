package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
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
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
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

    @Test
    fun `clan ranking maps the summary fields`() = runTest {
        server.enqueueFixture("beatleader/clans.json")

        val page = dataSource.getClans(page = 1, count = 3).assertSuccess()

        assertEquals("/clans?page=1&count=3", requestTarget())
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

        val page = dataSource.getClanMembers("CATT", page = 1, count = 2).assertSuccess()

        assertEquals("/clan/CATT?page=1&count=2", requestTarget())
        assertEquals(256, page.total)
        assertEquals(listOf("blobby56879", "Orbit"), page.items.map { it.name })
        assertEquals(4, page.items.first().rank)
        assertEquals("FR", page.items.first().country)
        assertEquals("323214", page.items.last().id)
    }

    @Test
    fun `captured maps carry the clan result and the map`() = runTest {
        server.enqueueFixture("beatleader/clan_catt_maps.json")

        val page = dataSource.getClanMaps("CATT", page = 1, count = 2).assertSuccess()

        assertEquals("/clan/CATT/maps?page=1&count=2", requestTarget())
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
    fun `captured map items without a recognised difficulty are skipped`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 2, "page": 1, "total": 2}, "data": [
              {"id": 1, "rank": 1, "pp": 1.0, "leaderboardId": "a",
               "leaderboard": {"id": "a", "song": {"hash": "h", "name": "n"}, "difficulty": {"value": 99, "modeName": "Standard"}}},
              {"id": 2, "rank": 2, "pp": 2.0, "leaderboardId": "b",
               "leaderboard": {"id": "b", "song": {"hash": "h2", "name": "n2"}, "difficulty": {"value": 9, "modeName": "Standard"}}}
            ]}""",
        )

        val items = dataSource.getClanMaps("X", 1, 2).assertSuccess().items

        assertEquals(listOf("b"), items.map { it.leaderboardId })
    }

    @Test
    fun `a clan tag with special characters is escaped in the path`() = runTest {
        server.enqueueFixture("beatleader/clan_catt.json")

        dataSource.getClanMembers("A B/c", page = 1, count = 2).assertSuccess()

        assertEquals("/clan/A%20B%2Fc?page=1&count=2", requestTarget())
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
