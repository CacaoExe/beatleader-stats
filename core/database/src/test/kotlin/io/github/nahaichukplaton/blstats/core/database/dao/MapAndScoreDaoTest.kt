package io.github.nahaichukplaton.blstats.core.database.dao

import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.inMemoryDatabase
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.database.testMap
import io.github.nahaichukplaton.blstats.core.database.testScore
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.model.Score
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class MapAndScoreDaoTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var mapDao: MapDao
    private lateinit var scoreDao: ScoreDao

    private val hashA = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    private val hashB = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        mapDao = database.mapDao()
        scoreDao = database.scoreDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun save(vararg scores: Score) {
        mapDao.upsertMaps(scores.map { it.map.toEntity() }.distinctBy { it.hash })
        scoreDao.upsertScores(scores.map { it.toEntity() })
    }

    @Test
    fun `map is stored under lower case hash`() = runTest {
        val map = testMap(hash = hashA.uppercase())

        mapDao.upsertMaps(listOf(map.toEntity()))

        assertEquals(map.copy(hash = hashA), mapDao.getMap(hashA)?.toModel())
        assertNull(mapDao.getMap(hashB))
    }

    @Test
    fun `map from a score does not erase BeatSaver urls`() = runTest {
        val fromBeatSaver = testMap(
            hash = hashA,
            previewUrl = "https://example.com/a.mp3",
            downloadUrl = "https://example.com/a.zip",
        )
        mapDao.upsertMaps(listOf(fromBeatSaver.toEntity()))

        mapDao.upsertMaps(listOf(testMap(hashA).copy(name = "Renamed").toEntity()))

        assertEquals(fromBeatSaver.copy(name = "Renamed"), mapDao.getMap(hashA)?.toModel())
    }

    @Test
    fun `score survives a round trip through the database`() = runTest {
        val score = testScore(id = 1, map = testMap(hashA))

        save(score)

        assertEquals(score, scoreDao.getScore(score.id)?.toModel())
    }

    @Test
    fun `score without modifiers has an empty modifier list`() = runTest {
        save(testScore(id = 1, modifiers = emptyList()))

        val stored = checkNotNull(scoreDao.getScore(1)).toModel()
        assertEquals(emptyList<String>(), stored.modifiers)
    }

    @Test
    fun `saving a score again updates it`() = runTest {
        save(testScore(id = 1, pp = 100.0))

        save(testScore(id = 1, pp = 150.0))

        assertEquals(150.0, scoreDao.getScore(1)?.score?.pp)
    }

    @Test
    fun `score on map is found by player, hash, difficulty and mode`() = runTest {
        val expertPlus = testScore(id = 1, map = testMap(hashA), difficulty = Difficulty.ExpertPlus)
        val expert = testScore(id = 2, map = testMap(hashA), difficulty = Difficulty.Expert)
        val otherMap = testScore(id = 3, map = testMap(hashB))
        val otherPlayer = testScore(id = 4, map = testMap(hashA), playerId = "other")
        save(expertPlus, expert, otherMap, otherPlayer)

        val found = scoreDao.getScoreOnMap(expert.playerId, hashA, Difficulty.Expert.apiValue, "Standard")

        assertEquals(expert, found?.toModel())
        assertNull(scoreDao.getScoreOnMap(expert.playerId, hashA, Difficulty.Easy.apiValue, "Standard"))
        assertNull(scoreDao.getScoreOnMap(expert.playerId, hashA, Difficulty.Expert.apiValue, "OneSaber"))
        assertNull(scoreDao.getScoreOnMap("nobody", hashA, Difficulty.Expert.apiValue, "Standard"))
    }

    @Test
    fun `score on map is the newest when the player has several`() = runTest {
        val old = testScore(id = 1, map = testMap(hashA), pp = 100.0, postedAtDay = 0)
        val improved = testScore(id = 2, map = testMap(hashA), pp = 150.0, postedAtDay = 5)
        save(old, improved)

        val found = scoreDao.getScoreOnMap(old.playerId, hashA, Difficulty.ExpertPlus.apiValue, "Standard")

        assertEquals(improved, found?.toModel())
    }

    @Test
    fun `preview window is stored under lower case hash`() = runTest {
        val window = PreviewWindow(start = 61_500.milliseconds, duration = 12.seconds)

        mapDao.upsertPreviewWindow(window.toEntity(hashA.uppercase()))

        assertEquals(window, mapDao.getPreviewWindow(hashA)?.toModel())
        assertNull(mapDao.getPreviewWindow(hashB))
    }
}
