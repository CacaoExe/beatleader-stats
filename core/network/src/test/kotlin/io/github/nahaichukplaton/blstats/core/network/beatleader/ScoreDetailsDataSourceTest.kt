package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertFailure
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import io.github.nahaichukplaton.blstats.core.network.enqueueJson
import io.github.nahaichukplaton.blstats.core.network.fixture
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ScoreDetailsDataSourceTest {
    private val server = MockWebServer()
    private lateinit var network: TestNetwork

    private val scoreId = 35210741L

    @BeforeEach
    fun setUp() {
        server.start()
        network = TestNetwork(server)
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    // region Скор по ID

    @Test
    fun `score by id is mapped with the map and difficulty from the response`() = runTest {
        server.enqueueFixture("beatleader/score_by_id.json")

        val score = network.beatLeader.getScore(scoreId).assertSuccess()

        assertEquals("/score/$scoreId", server.takeRequest().url.encodedPath)
        assertEquals(scoreId, score.id)
        assertEquals("76561190000000001", score.playerId)
        assertEquals("b72491", score.leaderboardId)
        assertEquals(0.8797331, score.accuracy, 1e-6)
        assertEquals(356.37183, score.pp, 1e-3)
        assertEquals(1218, score.rank)
        assertEquals(listOf("PM"), score.modifiers)
        assertEquals(10, score.missedNotes)
        assertEquals(8, score.badCuts)
        assertEquals(310, score.maxCombo)
        assertEquals(1193899, score.baseScore)
        assertEquals(Instant.ofEpochSecond(1792607977), score.postedAt)
        assertTrue(score.hasReplay)

        assertEquals("2dddd6672560cb2c1d4c689ff31b5ea58ef1641e", score.map.hash)
        assertEquals("Falling", score.map.name)
        assertEquals("Teuflum", score.map.mapper)
        assertEquals(
            "https://eu.cdn.beatsaver.com/2dddd6672560cb2c1d4c689ff31b5ea58ef1641e.jpg",
            score.map.coverUrl,
        )
        // В этом ответе у песни нет bpm и длительности: длительность берём из сложности, bpm неизвестен.
        assertEquals(194.seconds, score.map.duration)
        assertEquals(0.0, score.map.bpm)

        assertEquals(Difficulty.ExpertPlus, score.difficulty.difficulty)
        assertEquals("Standard", score.difficulty.mode)
        assertEquals(9.882462, checkNotNull(score.difficulty.stars), 1e-6)
        assertTrue(score.difficulty.ranked)
    }

    @Test
    fun `unknown score id is NotFound`() = runTest {
        server.enqueueEmpty(code = 404)

        assertEquals(DataResult.Failure(DataError.NotFound), network.beatLeader.getScore(1))
    }

    @Test
    fun `score by id without a map in the response is Unknown`() = runTest {
        server.enqueueJson("""{"id": 1}""")

        assertInstanceOf(DataError.Unknown::class.java, network.beatLeader.getScore(1).assertFailure())
    }

    // endregion

    // region Скорстаты

    @Test
    fun `score stats are mapped from the cdn response`() = runTest {
        server.enqueueFixture("beatleader/scorestats.json")

        val stats = network.scoreStats.getScoreStats(scoreId).assertSuccess()

        assertEquals("/$scoreId.json", server.takeRequest().url.encodedPath)
        assertHand(
            HandStats(
                averageCut = 105.91041,
                misses = 4,
                badCuts = 7,
                bombCuts = 0,
                timing = 0.034200355,
                preswing = 1.215602,
                postswing = 1.1930686,
            ),
            stats.left,
        )
        assertHand(
            HandStats(
                averageCut = 107.93532,
                misses = 6,
                badCuts = 1,
                bombCuts = 0,
                timing = 0.026142698,
                preswing = 1.2539912,
                postswing = 1.2539492,
            ),
            stats.right,
        )
        assertEquals(ScoreStats.GRID_COLUMNS * ScoreStats.GRID_ROWS, stats.gridAccuracy.size)
        assertEquals(104.048386, stats.gridAccuracy.first(), 1e-4)
        assertEquals(108.138214, stats.gridAccuracy.last(), 1e-4)
        assertEquals(0.9304038, stats.fcAccuracy, 1e-6)
        assertEquals(193, stats.accuracyGraph.size)
        assertEquals(1.0, stats.accuracyGraph.first(), 1e-6)
        assertEquals(0.8805643, stats.accuracyGraph.last(), 1e-6)
        assertEquals(310, stats.maxCombo)
        assertEquals(0, stats.pauseCount)
        assertEquals(Duration.ZERO, stats.pauseDuration)
        assertTrue(stats.won)
        assertNull(stats.failTime)
    }

    @Test
    fun `failed play has a fail time and pauses`() = runTest {
        val failed = fixture("beatleader/scorestats.json")
            .replace("\"won\": true", "\"won\": false")
            .replace("\"failTime\": 0.0", "\"failTime\": 61.5")
            .replace("\"nbOfPause\": 0", "\"nbOfPause\": 2")
            .replace("\"totalPauseDuration\": 0.0", "\"totalPauseDuration\": 12.25")
        server.enqueueJson(failed)

        val stats = network.scoreStats.getScoreStats(scoreId).assertSuccess()

        assertFalse(stats.won)
        assertEquals(61.5.seconds, stats.failTime)
        assertEquals(2, stats.pauseCount)
        assertEquals(12.25.seconds, stats.pauseDuration)
    }

    @Test
    fun `score without stats is NotFound`() = runTest {
        server.enqueueEmpty(code = 404)

        assertEquals(DataResult.Failure(DataError.NotFound), network.scoreStats.getScoreStats(1))
    }

    private fun assertHand(expected: HandStats, actual: HandStats) {
        assertEquals(expected.averageCut, actual.averageCut, 1e-4)
        assertEquals(expected.misses, actual.misses)
        assertEquals(expected.badCuts, actual.badCuts)
        assertEquals(expected.bombCuts, actual.bombCuts)
        assertEquals(expected.timing, actual.timing, 1e-6)
        assertEquals(expected.preswing, actual.preswing, 1e-6)
        assertEquals(expected.postswing, actual.postswing, 1e-6)
    }

    // endregion
}
