package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

class EventDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: EventDataSource

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).events
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun requestTarget(): String = server.takeRequest().url.run { encodedPath + "?" + (encodedQuery ?: "") }

    @Test
    fun `events carry the playlist and the leader`() = runTest {
        server.enqueueFixture("beatleader/events.json")

        val page = dataSource.getEvents(page = 1, count = 2).assertSuccess()

        assertEquals("/events?page=1&count=2", requestTarget())
        assertEquals(76, page.total)
        assertTrue(page.hasMore)
        val event = page.items.first()
        assertEquals(88, event.id)
        assertEquals("Better Speed!", event.name)
        assertTrue(event.description.startsWith("Compete with"))
        assertEquals("https://cdn.assets.beatleader.com/112243-event.png", event.imageUrl)
        assertEquals(Instant.ofEpochSecond(1_795_204_800), event.endsAt)
        assertEquals(112243, event.playlistId)
        assertEquals(EventScoreUnit.Pp, event.scoreUnit)
        assertEquals(245, event.playerCount)
        val leader = event.leader!!
        assertEquals("76561190000000001", leader.id)
        assertEquals("Player 1", leader.name)
        assertEquals("US", leader.country)
        assertEquals(41, leader.rank)
        assertNull(leader.stats)
    }

    @Test
    fun `an event without maps and leader has nulls`() = runTest {
        server.enqueueFixture("beatleader/events.json")

        val event = dataSource.getEvents(page = 1, count = 2).assertSuccess().items.last()

        assertEquals(63, event.id)
        assertNull(event.playlistId)
        assertNull(event.leader)
        assertEquals(0, event.playerCount)
    }

    @Test
    fun `the score unit depends on the event type and on two old events`() = runTest {
        // Пары «ID, тип» как у сервера, последняя — тип, которого приложение не знает.
        val events = listOf(77 to 1, 87 to 2, 88 to 3, 85 to 0, 62 to 0, 32 to 0, 48 to 0, 99 to 9)
        val data = events.joinToString { (id, type) -> """{"id": $id, "name": "n", "eventType": $type}""" }
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 9, "page": 1, "total": 9}, "data": [$data, {"id": 100, "name": "n"}]}""",
        )

        val units = dataSource.getEvents(page = 1, count = 9).assertSuccess().items.associate { it.id to it.scoreUnit }

        assertEquals(
            mapOf(
                77 to EventScoreUnit.Points,
                87 to EventScoreUnit.Points,
                88 to EventScoreUnit.Pp,
                85 to EventScoreUnit.Pp,
                62 to EventScoreUnit.Pp,
                32 to EventScoreUnit.Scores,
                48 to EventScoreUnit.Scores,
                99 to EventScoreUnit.Pp,
                100 to EventScoreUnit.Pp,
            ),
            units,
        )
    }

    @Test
    fun `broken events are skipped and a broken leader is dropped`() = runTest {
        server.enqueueJson(
            """{"metadata": {"itemsPerPage": 4, "page": 1, "total": 4}, "data": [
              {"id": null, "name": "No id"},
              {"id": 2, "name": null},
              {"id": "three", "name": "Wrong type"},
              {"id": 4, "name": "Good", "description": null, "image": "", "leader": {"id": null, "name": "x"}}
            ]}""",
        )

        val event = dataSource.getEvents(page = 1, count = 4).assertSuccess().items.single()

        assertEquals(4, event.id)
        assertEquals("", event.description)
        assertNull(event.imageUrl)
        assertNull(event.endsAt)
        assertNull(event.leader)
    }

    @Test
    fun `participants keep the score and ranks of the event`() = runTest {
        server.enqueueFixture("beatleader/event_players.json")

        val page = dataSource.getParticipants(88, page = 1, count = 3).assertSuccess()

        assertEquals("/event/88/players?page=1&count=3", requestTarget())
        assertEquals(140, page.total)
        assertEquals(3, page.items.size)
        assertEquals(
            EventParticipant(
                id = "76561190000000003",
                name = "Player 3",
                avatarUrl = "https://cdn.assets.beatleader.com/76561190000000003.png",
                country = "RU",
                score = 6945.1577,
                rank = 3,
                countryRank = 1,
            ),
            page.items.last(),
        )
    }

    @Test
    fun `an unknown event has no participants`() = runTest {
        // Сервер отвечает 200 и пустым списком, а не 404.
        server.enqueueFixture("beatleader/maps_empty.json")

        val page = dataSource.getParticipants(99_999_999, page = 1, count = 3).assertSuccess()

        assertEquals(emptyList<EventParticipant>(), page.items)
        assertFalse(page.hasMore)
    }

    @Test
    fun `http 404 and a lost connection are failures`() = runTest {
        server.enqueueEmpty(404)
        assertEquals(DataError.NotFound, dataSource.getEvents(page = 1, count = 2).assertFailure())

        server.close()
        assertEquals(DataError.Network, dataSource.getParticipants(88, page = 1, count = 3).assertFailure())
    }
}
