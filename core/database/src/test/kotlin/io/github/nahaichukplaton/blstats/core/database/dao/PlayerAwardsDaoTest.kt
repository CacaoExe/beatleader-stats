package io.github.nahaichukplaton.blstats.core.database.dao

import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.inMemoryDatabase
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class PlayerAwardsDaoTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var dao: PlayerAwardsDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        dao = database.playerAwardsDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun badge(id: Int, link: String? = "https://example.com/$id") = Badge(
        id = id,
        description = "Badge $id",
        imageUrl = "https://example.com/$id.png",
        link = link,
        awardedAt = Instant.ofEpochSecond(1_700_000_000L + id),
    )

    private fun achievement(id: Int, iconUrl: String? = "https://example.com/a$id.png") = Achievement(
        id = id,
        name = "Achievement $id",
        description = "Description $id",
        iconUrl = iconUrl,
        level = 1,
        maxLevel = 3,
        levelName = "Level $id",
        awardedAt = Instant.ofEpochSecond(1_710_000_000L + id),
    )

    private suspend fun save(playerId: String, badges: List<Badge>, achievements: List<Achievement>) =
        dao.replaceAwards(
            playerId,
            badges.mapIndexed { index, badge -> badge.toEntity(playerId, index) },
            achievements.mapIndexed { index, item -> item.toEntity(playerId, index) },
        )

    private suspend fun badgesOf(playerId: String) = dao.observeBadges(playerId).first().map { it.toModel() }

    private suspend fun achievementsOf(playerId: String) =
        dao.observeAchievements(playerId).first().map { it.toModel() }

    @Test
    fun `nothing is stored before the first save`() = runTest {
        assertEquals(emptyList<Badge>(), badgesOf("p1"))
        assertEquals(emptyList<Achievement>(), achievementsOf("p1"))
    }

    @Test
    fun `badges and achievements round trip in the order they were saved`() = runTest {
        save("p1", listOf(badge(3), badge(1, link = null), badge(2)), listOf(achievement(9), achievement(4, null)))

        assertEquals(listOf(badge(3), badge(1, link = null), badge(2)), badgesOf("p1"))
        assertEquals(listOf(achievement(9), achievement(4, null)), achievementsOf("p1"))
        assertNull(badgesOf("p1")[1].link)
    }

    @Test
    fun `saving again replaces what was there`() = runTest {
        save("p1", listOf(badge(1), badge(2)), listOf(achievement(1)))

        save("p1", listOf(badge(2)), emptyList())

        assertEquals(listOf(badge(2)), badgesOf("p1"))
        assertEquals(emptyList<Achievement>(), achievementsOf("p1"))
    }

    @Test
    fun `players do not share awards`() = runTest {
        save("p1", listOf(badge(1)), listOf(achievement(1)))
        save("p2", listOf(badge(1), badge(2)), emptyList())

        assertEquals(listOf(badge(1)), badgesOf("p1"))
        assertEquals(listOf(badge(1), badge(2)), badgesOf("p2"))
        assertEquals(listOf(achievement(1)), achievementsOf("p1"))
    }

    @Test
    fun `awards are saved for a player that is not in the players table`() = runTest {
        save("unknown", listOf(badge(1)), listOf(achievement(1)))

        assertEquals(1, badgesOf("unknown").size)
    }
}
