package io.github.nahaichukplaton.blstats.core.database.dao

import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.inMemoryDatabase
import io.github.nahaichukplaton.blstats.core.database.mapper.toClanEntities
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.database.testHistoryPoint
import io.github.nahaichukplaton.blstats.core.database.testPlayer
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlayerDaoTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var playerDao: PlayerDao
    private lateinit var historyDao: RankHistoryDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        playerDao = database.playerDao()
        historyDao = database.rankHistoryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun save(player: Player, requestedId: String = player.id) =
        playerDao.upsertPlayer(player.toEntity(), player.toClanEntities(), requestedId)

    private suspend fun load(id: String): Player? = playerDao.observePlayer(id).first()?.toModel()

    @Test
    fun `absent player is null`() = runTest {
        assertNull(load("no-such-id"))
    }

    @Test
    fun `player is stored with stats and clans in their original order`() = runTest {
        val player = testPlayer(clans = listOf(Clan(7, "ZZZ", "#000000"), Clan(3, "AAA", null)))

        save(player)

        assertEquals(player, load(player.id))
    }

    @Test
    fun `player without stats is stored without stats`() = runTest {
        val player = testPlayer(stats = null, clans = emptyList())

        save(player)

        assertEquals(player, load(player.id))
    }

    @Test
    fun `saving again replaces values and clans`() = runTest {
        val player = testPlayer()
        save(player)
        val updated = player.copy(pp = 9100.0, rank = 8000, clans = listOf(Clan(9, "NEW", "#123456")))

        save(updated)

        assertEquals(updated, load(player.id))
    }

    @Test
    fun `player is found by the id it was requested with`() = runTest {
        val player = testPlayer(id = "76561190000000001")

        save(player, requestedId = "1")

        assertEquals(player, load("1"))
        assertEquals(player, load(player.id))
        assertNull(load("2"))
    }

    @Test
    fun `players do not mix`() = runTest {
        val first = testPlayer(id = "a")
        val second = testPlayer(id = "b", clans = listOf(Clan(5, "BBB", null)))

        save(first)
        save(second)

        assertEquals(first, load("a"))
        assertEquals(second, load("b"))
    }

    @Test
    fun `history is returned from old to new`() = runTest {
        val points = listOf(testHistoryPoint(day = 2), testHistoryPoint(day = 0), testHistoryPoint(day = 1))

        historyDao.replaceHistory("a", points.map { it.toEntity("a") })

        val stored = historyDao.observeHistory("a").first().map { it.toModel() }
        assertEquals(points.sortedBy { it.timestamp }, stored)
    }

    @Test
    fun `replacing history drops old points of that player only`() = runTest {
        historyDao.replaceHistory("a", listOf(testHistoryPoint(0), testHistoryPoint(1)).map { it.toEntity("a") })
        historyDao.replaceHistory("b", listOf(testHistoryPoint(0)).map { it.toEntity("b") })

        historyDao.replaceHistory("a", listOf(testHistoryPoint(5, rank = 1)).map { it.toEntity("a") })

        assertEquals(listOf(testHistoryPoint(5, rank = 1)), historyDao.observeHistory("a").first().map { it.toModel() })
        assertEquals(1, historyDao.observeHistory("b").first().size)
    }
}
