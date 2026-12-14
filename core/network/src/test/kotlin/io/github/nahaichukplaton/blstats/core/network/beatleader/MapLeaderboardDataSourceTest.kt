package io.github.nahaichukplaton.blstats.core.network.beatleader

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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

class MapLeaderboardDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: MapLeaderboardDataSource

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).mapLeaderboards
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun requestTarget(): String = server.takeRequest().url.run { encodedPath + "?" + (encodedQuery ?: "") }

    @Test
    fun `page carries the map, the plays total and the entries`() = runTest {
        server.enqueueFixture("beatleader/leaderboard_page_fr.json")

        val page = dataSource.getLeaderboard("b72491", page = 1, count = 3, country = "FR").assertSuccess()

        assertEquals("/leaderboard/b72491?page=1&count=3&countries=fr", requestTarget())
        val board = page.leaderboard
        assertEquals("b72491", board.id)
        assertEquals("Falling", board.map.name)
        assertEquals("2dddd6672560cb2c1d4c689ff31b5ea58ef1641e", board.map.hash)
        assertEquals(Difficulty.ExpertPlus, board.difficulty.difficulty)
        assertEquals("Standard", board.difficulty.mode)
        // plays — размер отфильтрованного списка, а не всех результатов.
        assertEquals(90, board.totalPlays)
        assertEquals(90, page.entries.total)
        assertEquals(3, page.entries.itemsPerPage)
        assertEquals(1, page.entries.page)
        assertTrue(page.entries.hasMore)
    }

    @Test
    fun `a blank country means no country filter`() = runTest {
        server.enqueueFixture("beatleader/leaderboard_page_fr.json")

        dataSource.getLeaderboard("b72491", page = 1, count = 3, country = " ").assertSuccess()

        assertEquals("/leaderboard/b72491?page=1&count=3", requestTarget())
    }

    @Test
    fun `entries use the global rank and the embedded player`() = runTest {
        server.enqueueFixture("beatleader/leaderboard_page_fr.json")

        val entries = dataSource.getLeaderboard("b72491", 1, 3, "fr").assertSuccess().entries.items

        assertEquals(listOf(38, 40, 71), entries.map { it.rank })
        val first = entries.first()
        assertEquals(26_690_148L, first.scoreId)
        assertEquals("Manxy", first.player.name)
        assertEquals("FR", first.player.country)
        assertEquals("76561199056628298", first.player.id)
        assertEquals(0.96558434, first.accuracy, 1e-9)
        assertEquals(550.9273, first.pp, 1e-9)
        assertFalse(first.fullCombo)
        assertEquals(0, first.missedNotes)
        assertEquals(1, first.badCuts)
        // timeset приходит строкой, поэтому время берётся из timepost.
        assertEquals(Instant.ofEpochSecond(1_758_729_465), first.postedAt)
    }

    @Test
    fun `without a country the filter is not sent`() = runTest {
        server.enqueueFixture("beatleader/leaderboard_page_fr.json")

        dataSource.getLeaderboard("b72491", page = 2, count = 50).assertSuccess()

        assertEquals("/leaderboard/b72491?page=2&count=50", requestTarget())
    }

    @Test
    fun `the last page has no more`() = runTest {
        server.enqueueJson(
            """{"id": "x", "plays": 3,
              "song": {"hash": "h", "name": "n"},
              "difficulty": {"value": 9, "modeName": "Standard", "status": 3, "stars": 10.0},
              "scores": [
                {"id": 1, "rank": 1, "accuracy": 0.9, "player": {"id": "1", "name": "a"}},
                {"id": 2, "rank": 2, "accuracy": 0.8, "player": {"id": "2", "name": "b"}},
                {"id": 3, "rank": 3, "accuracy": 0.7, "player": {"id": "3", "name": "c"}}
              ]}""",
        )

        val page = dataSource.getLeaderboard("x", page = 1, count = 3).assertSuccess()

        assertFalse(page.entries.hasMore)
        assertTrue(page.leaderboard.difficulty.ranked)
    }

    @Test
    fun `an unknown leaderboard is NotFound`() = runTest {
        server.enqueueEmpty(404)

        assertEquals(DataError.NotFound, dataSource.getLeaderboard("zzzzz", 1, 3).assertFailure())
    }

    @Test
    fun `a leaderboard without a map is Unknown`() = runTest {
        server.enqueueJson("""{"id": "x", "plays": 1, "scores": []}""")

        assertInstanceOf(DataError.Unknown::class.java, dataSource.getLeaderboard("x", 1, 3).assertFailure())
    }

    @Test
    fun `entries without a player are skipped`() = runTest {
        server.enqueueJson(
            """{"id": "x", "plays": 2,
              "song": {"hash": "h", "name": "n"},
              "difficulty": {"value": 9, "modeName": "Standard"},
              "scores": [
                {"id": 1, "rank": 1, "accuracy": 0.9},
                {"id": 2, "rank": 2, "accuracy": 0.8, "player": {"id": "2", "name": "b"}}
              ]}""",
        )

        val entries = dataSource.getLeaderboard("x", 1, 3).assertSuccess().entries.items

        assertEquals(listOf(2L), entries.map { it.scoreId })
    }
}
