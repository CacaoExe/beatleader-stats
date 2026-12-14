package io.github.nahaichukplaton.blstats.feature.compare.domain

import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.getOrNull
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ComparePlayersUseCaseTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob

    // В SampleData Alice играла три карты (скоры 1–3), Bob — вторую и третью (скоры 4–5).
    private val aliceOnFirst = SampleData.scores[0]
    private val aliceOnSecond = SampleData.scores[1]
    private val aliceOnThird = SampleData.scores[2]
    private val bobOnSecond = SampleData.scores[3]
    private val bobOnThird = SampleData.scores[4]

    private val players = FakePlayerRepository()

    private fun useCase(scores: RecordingScoreRepository) = ComparePlayersUseCase(players, scores)

    private fun recording(scores: List<Score> = SampleData.scores) =
        RecordingScoreRepository(FakeScoreRepository(scores))

    private suspend fun ComparePlayersUseCase.compare(topCount: Int = 50) =
        checkNotNull(invoke(alice.id, bob.id, topCount).getOrNull()) { "comparison failed" }

    @Test
    fun `reopening a fresh pair makes no requests`() = runTest {
        val fake = FakeScoreRepository()
        val useCase = ComparePlayersUseCase(players, fake)
        val first = checkNotNull(useCase(alice.id, bob.id).getOrNull())
        val profileRequests = players.refreshRequests.size
        val topRequests = fake.topRequests.size
        val lookups = fake.scoreOnMapRequests.size
        assertTrue(topRequests > 0 && lookups > 0)

        val second = checkNotNull(useCase(alice.id, bob.id).getOrNull())

        assertEquals(first, second)
        assertEquals(profileRequests, players.refreshRequests.size)
        assertEquals(topRequests, fake.topRequests.size)
        assertEquals(lookups, fake.scoreOnMapRequests.size)
    }

    @Test
    fun `forced comparison requests everything again`() = runTest {
        val fake = FakeScoreRepository()
        val useCase = ComparePlayersUseCase(players, fake)
        useCase(alice.id, bob.id)
        val profileRequests = players.refreshRequests.size
        val topRequests = fake.topRequests.size
        val lookups = fake.scoreOnMapRequests.size

        useCase(alice.id, bob.id, force = true)

        assertEquals(profileRequests + 2, players.refreshRequests.size)
        assertEquals(topRequests + 2, fake.topRequests.size)
        assertEquals(lookups * 2, fake.scoreOnMapRequests.size)
    }

    @Test
    fun `cached result is null before the first load`() = runTest {
        assertNull(ComparePlayersUseCase(players, FakeScoreRepository()).cached(alice.id, bob.id))
    }

    @Test
    fun `cached result equals the loaded one and uses no requests`() = runTest {
        val fake = FakeScoreRepository()
        val useCase = ComparePlayersUseCase(players, fake)
        val loaded = checkNotNull(useCase(alice.id, bob.id).getOrNull())
        val requests = fake.topRequests.size + fake.scoreOnMapRequests.size + players.refreshRequests.size

        val cached = useCase.cached(alice.id, bob.id)

        assertEquals(loaded, cached)
        assertEquals(requests, fake.topRequests.size + fake.scoreOnMapRequests.size + players.refreshRequests.size)
    }

    @Test
    fun `cached result is null while a lookup of a missing score was never made`() = runTest {
        val fake = FakeScoreRepository()
        val useCase = ComparePlayersUseCase(players, fake)
        // Только профили и топы: скор Bob на первой карте Alice ещё не запрашивался.
        players.refreshPlayer(alice.id)
        players.refreshPlayer(bob.id)
        fake.getTopScores(alice.id, 50)
        fake.getTopScores(bob.id, 50)

        assertNull(useCase.cached(alice.id, bob.id))
    }

    @Test
    fun `maps from both tops are common and keep the order of the first player`() = runTest {
        val result = useCase(recording()).compare()

        assertEquals(alice, result.playerA)
        assertEquals(bob, result.playerB)
        assertEquals(
            listOf(aliceOnFirst.key, aliceOnSecond.key, aliceOnThird.key),
            result.maps.map { it.key },
        )
        assertEquals(listOf(aliceOnSecond.key, aliceOnThird.key), result.commonMaps.map { it.key })
        assertEquals(aliceOnSecond, result.maps[1].scoreA)
        assertEquals(bobOnSecond, result.maps[1].scoreB)
    }

    @Test
    fun `map played by one player stays one-sided after the lookup`() = runTest {
        val scores = recording()

        val result = useCase(scores).compare()

        val first = result.maps.first()
        assertEquals(aliceOnFirst, first.scoreA)
        assertNull(first.scoreB)
        assertEquals(listOf(bob.id to aliceOnFirst.key), scores.lookups)
    }

    @Test
    fun `score missing from the top is loaded with a lookup`() = runTest {
        val scores = recording()

        // В топ-1 у Alice первая карта, у Bob вторая: вторую Alice играла, но в её топ-1 она не попала.
        val result = useCase(scores).compare(topCount = 1)

        assertEquals(listOf(aliceOnFirst.key, bobOnSecond.key), result.maps.map { it.key })
        assertEquals(aliceOnSecond, result.maps[1].scoreA)
        assertEquals(bobOnSecond, result.maps[1].scoreB)
        assertEquals(
            setOf(bob.id to aliceOnFirst.key, alice.id to bobOnSecond.key),
            scores.lookups.toSet(),
        )
    }

    @Test
    fun `maps already common are not looked up`() = runTest {
        val scores = recording(listOf(aliceOnSecond, aliceOnThird, bobOnSecond, bobOnThird))

        val result = useCase(scores).compare()

        assertEquals(2, result.commonMaps.size)
        assertTrue(scores.lookups.isEmpty())
    }

    @Test
    fun `hash case does not matter when matching maps`() = runTest {
        val upper = bobOnSecond.copy(map = bobOnSecond.map.copy(hash = bobOnSecond.map.hash.uppercase()))
        val scores = recording(listOf(aliceOnSecond, upper))

        val result = useCase(scores).compare()

        assertEquals(1, result.commonMaps.size)
        assertTrue(scores.lookups.isEmpty())
    }

    @Test
    fun `same map on another difficulty is a different leaderboard`() = runTest {
        val expertPlus = bobOnSecond.copy(
            difficulty = bobOnSecond.difficulty.copy(difficulty = Difficulty.ExpertPlus),
        )
        val scores = recording(listOf(aliceOnSecond, expertPlus))

        val result = useCase(scores).compare()

        assertEquals(2, result.maps.size)
        assertTrue(result.commonMaps.isEmpty())
    }

    @Test
    fun `wins are counted by accuracy on common maps`() = runTest {
        val result = useCase(recording()).compare()

        // Вторая карта: Alice 93,12 % против 91,05 %. Третья: Bob 97,01 % против 96,55 %.
        assertEquals(ComparisonSide.A, result.maps[1].winner)
        assertEquals(ComparisonSide.B, result.maps[2].winner)
        assertEquals(1, result.winsA)
        assertEquals(1, result.winsB)
    }

    @Test
    fun `player compared with themselves has only common maps and no lookups`() = runTest {
        val scores = recording()

        val result = checkNotNull(useCase(scores)(alice.id, alice.id).getOrNull())

        assertEquals(3, result.commonMaps.size)
        assertEquals(3, result.ties)
        assertTrue(scores.lookups.isEmpty())
    }

    @Test
    fun `unknown player gives not found`() = runTest {
        val result = useCase(recording())(alice.id, "no-such-id")

        assertEquals(DataResult.Failure(DataError.NotFound), result)
    }

    @Test
    fun `failed top list fails the comparison`() = runTest {
        val scores = recording()
        scores.topError = DataError.Network

        assertEquals(DataResult.Failure(DataError.Network), useCase(scores)(alice.id, bob.id))
    }

    @Test
    fun `failed lookup fails the comparison instead of hiding the score`() = runTest {
        val scores = recording()
        scores.lookupError = DataError.RateLimited()

        assertEquals(DataResult.Failure(DataError.RateLimited()), useCase(scores)(alice.id, bob.id))
    }

    @Test
    fun `cached player is used when the profile cannot be refreshed`() = runTest {
        players.refreshPlayer(alice.id)
        players.refreshPlayer(bob.id)
        players.error = DataError.Network

        val result = useCase(recording()).compare()

        assertEquals(alice, result.playerA)
    }

    @Test
    fun `lookups run with limited concurrency`() = runTest {
        val manyMaps = (1..20).map { index ->
            aliceOnFirst.copy(
                id = 100L + index,
                map = aliceOnFirst.map.copy(hash = index.toString().padStart(40, 'a')),
            )
        }
        val scores = recording(manyMaps)
        scores.lookupDelayMillis = 100

        val result = useCase(scores).compare()

        assertEquals(20, result.maps.size)
        assertEquals(20, scores.lookups.size)
        assertEquals(ComparePlayersUseCase.MAX_PARALLEL_LOOKUPS, scores.maxParallelLookups)
    }
}

/** Запоминает догрузки скоров и умеет ронять отдельные виды запросов, остальное делегирует [delegate]. */
private class RecordingScoreRepository(
    private val delegate: ScoreRepository,
) : ScoreRepository by delegate {
    val lookups = mutableListOf<Pair<String, LeaderboardKey>>()
    var topError: DataError? = null
    var lookupError: DataError? = null
    var lookupDelayMillis = 0L
    var maxParallelLookups = 0
        private set

    private var runningLookups = 0

    override suspend fun getTopScores(playerId: String, count: Int, force: Boolean): DataResult<List<Score>> =
        topError?.let { DataResult.Failure(it) } ?: delegate.getTopScores(playerId, count, force)

    override suspend fun getScoreOnMap(playerId: String, key: LeaderboardKey, force: Boolean): DataResult<Score?> {
        lookups += playerId to key
        runningLookups++
        maxParallelLookups = maxOf(maxParallelLookups, runningLookups)
        try {
            delay(lookupDelayMillis)
            return lookupError?.let { DataResult.Failure(it) } ?: delegate.getScoreOnMap(playerId, key, force)
        } finally {
            runningLookups--
        }
    }
}
