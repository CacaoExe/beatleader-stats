package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

class PlayerAwardsDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: PlayerAwardsDataSource

    private val playerId = "76561199080950125"

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).playerAwards
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun requestPath(): String = server.takeRequest().url.encodedPath

    @Test
    fun `badges come from the player profile`() = runTest {
        server.enqueueFixture("beatleader/player_badges.json")

        val badges = dataSource.getPlayerBadges(playerId).assertSuccess()

        assertEquals("/player/$playerId", requestPath())
        assertEquals(3, badges.size)
        val first = badges.single { it.id == 1210 }
        assertEquals(listOf(1359, 1302, 1210), badges.map { it.id })
        assertEquals("Ghost Notes competition champion! Halloween 2023", first.description)
        assertEquals("https://cdn.assets.beatleader.com/spookbadgetop1.png", first.imageUrl)
        assertEquals("https://www.beatleader.com/event/38", first.link)
        assertEquals(Instant.ofEpochSecond(1_698_883_313), first.awardedAt)
    }

    @Test
    fun `hidden badges are dropped and the rest sorted by priority then newest first`() = runTest {
        server.enqueueJson(
            """
            {"id": "1", "name": "p", "badges": [
              {"id": 1, "description": "old", "image": "a.png", "link": null, "hidden": false, "priority": 0, "timeset": 100},
              {"id": 2, "description": "secret", "image": "b.png", "hidden": true, "priority": 0, "timeset": 300},
              {"id": 3, "description": "new", "image": "c.png", "hidden": false, "priority": 0, "timeset": 200},
              {"id": 4, "description": "pinned", "image": "d.png", "hidden": false, "priority": 5, "timeset": 50}
            ]}
            """.trimIndent(),
        )

        val badges = dataSource.getPlayerBadges("1").assertSuccess()

        assertEquals(listOf(4, 3, 1), badges.map { it.id })
        assertNull(badges.last().link)
    }

    @Test
    fun `a player without badges has an empty list`() = runTest {
        server.enqueueJson("""{"id": "1", "name": "p", "badges": null}""")

        assertEquals(emptyList<Any>(), dataSource.getPlayerBadges("1").assertSuccess())
    }

    @Test
    fun `badges of an unknown player are NotFound`() = runTest {
        server.enqueueEmpty(404)

        assertEquals(DataError.NotFound, dataSource.getPlayerBadges("0").assertFailure())
    }

    @Test
    fun `achievements take names from the description and the icon from the earned level`() = runTest {
        server.enqueueFixture("beatleader/player_achievements.json")

        val achievements = dataSource.getPlayerAchievements(playerId).assertSuccess()

        assertEquals("/player/$playerId/achievements", requestPath())
        assertEquals(2, achievements.size)
        val poll = achievements[0]
        assertEquals("Ranked Week 100", poll.name)
        assertEquals("Poll Participant", poll.levelName)
        assertEquals("https://cdn.assets.beatleader.com/Achievement-2-1-big.png", poll.iconUrl)
        assertEquals(1, poll.level)
        assertEquals(1, poll.maxLevel)
        assertEquals(Instant.ofEpochSecond(1_720_822_563), poll.awardedAt)
        // У второго достижения два уровня, получен первый.
        assertEquals(1, achievements[1].level)
        assertEquals(2, achievements[1].maxLevel)
        assertEquals("LoveLiver", achievements[1].levelName)
    }

    @Test
    fun `a player without achievements gets an empty list`() = runTest {
        server.enqueueFixture("beatleader/player_achievements_empty.json")

        assertEquals(emptyList<Any>(), dataSource.getPlayerAchievements("1").assertSuccess())
    }

    @Test
    fun `an achievement without level data keeps level one`() = runTest {
        server.enqueueJson(
            """[{"id": 1, "playerId": "1", "achievementDescriptionId": 3,
              "achievementDescription": {"id": 3, "name": "X", "description": null, "levels": []},
              "level": null, "timeset": 10}]""",
        )

        val item = dataSource.getPlayerAchievements("1").assertSuccess().single()

        assertEquals(1, item.level)
        assertEquals(1, item.maxLevel)
        assertEquals("", item.description)
        assertNull(item.iconUrl)
    }
}
