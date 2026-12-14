package io.github.nahaichukplaton.blstats.core.testing.repository

import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.model.getOrNull
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeScoreRepositoryTest {
    private val repository = FakeScoreRepository()
    private val alice = SampleData.alice
    private val bob = SampleData.bob

    @Test
    fun `top scores are sorted by pp descending and belong to the player`() = runTest {
        val scores = repository.observeScores(alice.id, ScoreSort.Top).asSnapshot()

        assertTrue(scores.isNotEmpty())
        assertTrue(scores.all { it.playerId == alice.id })
        assertEquals(scores.sortedByDescending { it.pp }, scores)
    }

    @Test
    fun `recent scores are sorted by date descending`() = runTest {
        val scores = repository.observeScores(alice.id, ScoreSort.Recent).asSnapshot()

        assertEquals(scores.sortedByDescending { it.postedAt }, scores)
        // В примерах порядок по дате отличается от порядка по pp, иначе тест ничего не проверяет.
        assertTrue(scores != scores.sortedByDescending { it.pp })
    }

    @Test
    fun `rank sort puts the best place first and stars sort puts unrated maps last`() = runTest {
        val base = SampleData.scores.filter { it.playerId == alice.id }
        val scores = listOf(
            base[0].copy(id = 1, rank = 30, difficulty = base[0].difficulty.copy(stars = 5.0)),
            base[1].copy(id = 2, rank = 1, difficulty = base[1].difficulty.copy(stars = null)),
            base[2].copy(id = 3, rank = 7, difficulty = base[2].difficulty.copy(stars = 9.0)),
        )
        val repository = FakeScoreRepository(scores = scores)

        val byRank = repository.observeScores(alice.id, ScoreSort.Rank).asSnapshot()
        val byStars = repository.observeScores(alice.id, ScoreSort.Stars).asSnapshot()

        assertEquals(listOf(2L, 3L, 1L), byRank.map { it.id })
        assertEquals(listOf(3L, 1L, 2L), byStars.map { it.id })
    }

    @Test
    fun `search filters by name, author or mapper`() = runTest {
        val base = SampleData.scores.filter { it.playerId == alice.id }
        val plain = base[0].map.copy(name = "Plain", author = "Nobody", mapper = "Nobody")
        val scores = listOf(
            base[0].copy(id = 1, map = plain.copy(name = "Love Song")),
            base[1].copy(id = 2, map = plain.copy(author = "LOVE Band")),
            base[2].copy(id = 3, map = plain.copy(mapper = "lover")),
            base[0].copy(id = 4, map = plain),
        )
        val repository = FakeScoreRepository(scores = scores)

        val found = repository.observeScores(alice.id, ScoreSort.Recent, search = "love").asSnapshot()

        assertEquals(setOf(1L, 2L, 3L), found.map { it.id }.toSet())
    }

    @Test
    fun `unknown player has no scores`() = runTest {
        assertEquals(emptyList<Nothing>(), repository.observeScores("no-such-id", ScoreSort.Top).asSnapshot())
    }

    @Test
    fun `score on map is found by key with any hash case`() = runTest {
        val expected = SampleData.scores.first { it.playerId == bob.id }
        val difficulty = expected.difficulty
        val key = LeaderboardKey(expected.map.hash.uppercase(), difficulty.difficulty, difficulty.mode)

        assertEquals(DataResult.Success(expected), repository.getScoreOnMap(bob.id, key))
    }

    @Test
    fun `map not played by the player is a success with null`() = runTest {
        val notPlayed = LeaderboardKey("ffffffffffffffffffffffffffffffffffffffff", Difficulty.Easy, "Standard")

        assertEquals(DataResult.Success(null), repository.getScoreOnMap(bob.id, notPlayed))
    }

    @Test
    fun `score on map fails with the configured error`() = runTest {
        repository.error = DataError.Network
        val key = SampleData.scores.first().key

        assertEquals(DataResult.Failure(DataError.Network), repository.getScoreOnMap(alice.id, key))
    }

    @Test
    fun `score is found by id`() = runTest {
        val expected = SampleData.scores.first { it.playerId == bob.id }

        assertEquals(DataResult.Success(expected), repository.getScore(expected.id))
    }

    @Test
    fun `unknown score id is NotFound`() = runTest {
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getScore(-1))
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getScoreStats(-1))
    }

    @Test
    fun `score stats match their score`() = runTest {
        val score = SampleData.scores.first { !it.fullCombo }

        val stats = checkNotNull(repository.getScoreStats(score.id).getOrNull())

        assertEquals(ScoreStats.GRID_COLUMNS * ScoreStats.GRID_ROWS, stats.gridAccuracy.size)
        assertEquals(score.missedNotes, stats.left.misses + stats.right.misses)
        assertEquals(score.pauses, stats.pauseCount)
        assertEquals(score.maxCombo, stats.maxCombo)
        assertTrue(stats.fcAccuracy >= score.accuracy)
        assertTrue(stats.accuracyGraph.isNotEmpty())
        assertTrue(stats.accuracyGraph.all { it in 0.0..1.0 })
    }

    @Test
    fun `score and stats requests fail with the configured error`() = runTest {
        repository.error = DataError.Network
        val id = SampleData.scores.first().id

        assertEquals(DataResult.Failure(DataError.Network), repository.getScore(id))
        assertEquals(DataResult.Failure(DataError.Network), repository.getScoreStats(id))
    }

    @Test
    fun `sample players have a common map and a map only one of them played`() {
        val aliceKeys = SampleData.scores.filter { it.playerId == alice.id }.map { it.key }.toSet()
        val bobKeys = SampleData.scores.filter { it.playerId == bob.id }.map { it.key }.toSet()

        assertTrue((aliceKeys intersect bobKeys).isNotEmpty())
        assertTrue((aliceKeys - bobKeys).isNotEmpty())
    }

    @Test
    fun `top scores list is sorted by pp and limited by count`() = runTest {
        val all = checkNotNull(repository.getTopScores(alice.id, count = 50).getOrNull())
        val one = checkNotNull(repository.getTopScores(alice.id, count = 1).getOrNull())

        assertEquals(listOf(1L, 2L, 3L), all.map { it.id })
        assertEquals(listOf(1L), one.map { it.id })
    }

    @Test
    fun `top scores list fails with the configured error`() = runTest {
        repository.error = DataError.Network

        assertEquals(DataResult.Failure(DataError.Network), repository.getTopScores(bob.id, count = 50))
    }
}
