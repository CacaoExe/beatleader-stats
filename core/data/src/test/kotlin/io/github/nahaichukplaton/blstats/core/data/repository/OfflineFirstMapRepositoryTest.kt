package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.network.beatsaver.BeatSaverDataSource
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineFirstMapRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var network: FakeBeatSaverDataSource
    private lateinit var repository: MapRepository
    private val log = RecordingDataLog()

    private val hash = "abcdef0123456789abcdef0123456789abcdef01"

    /** Карта, как её отдаёт BeatSaver: со ссылками и hash в верхнем регистре. */
    private val beatSaverMap = testMap(hash.uppercase()).copy(
        name = "BeatSaver name",
        coverUrl = "https://cdn.beatsaver.com/$hash.jpg",
        previewUrl = "https://cdn.beatsaver.com/$hash.mp3",
        downloadUrl = "https://cdn.beatsaver.com/$hash.zip",
    )

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        network = FakeBeatSaverDataSource()
        repository = OfflineFirstMapRepository(network, database.mapDao(), log)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `unknown map is loaded from BeatSaver and stored`() = runTest {
        network.maps[hash] = DataResult.Success(beatSaverMap)

        val result = repository.getMap(hash)

        assertEquals(DataResult.Success(beatSaverMap.copy(hash = hash)), result)
        assertEquals(beatSaverMap.previewUrl, database.mapDao().getMap(hash)?.previewUrl)
    }

    @Test
    fun `map with known links comes from the database without a request`() = runTest {
        network.maps[hash] = DataResult.Success(beatSaverMap)
        repository.getMap(hash)
        network.maps[hash] = DataResult.Failure(DataError.Network)

        val result = repository.getMap(hash)

        assertEquals(DataResult.Success(beatSaverMap.copy(hash = hash)), result)
        assertEquals(1, network.requests.size)
    }

    @Test
    fun `hash case does not matter`() = runTest {
        network.maps[hash] = DataResult.Success(beatSaverMap)
        repository.getMap(hash.uppercase())

        val result = repository.getMap(hash)

        assertEquals(DataResult.Success(beatSaverMap.copy(hash = hash)), result)
        assertEquals(1, network.requests.size)
    }

    @Test
    fun `map known from scores gets links and keeps its own data`() = runTest {
        // Карта из скора BeatLeader: ссылок BeatSaver в ней нет.
        val fromScore = testMap(hash)
        database.mapDao().upsertMaps(listOf(fromScore.toEntity()))
        network.maps[hash] = DataResult.Success(beatSaverMap)

        val result = repository.getMap(hash)

        val expected = fromScore.copy(previewUrl = beatSaverMap.previewUrl, downloadUrl = beatSaverMap.downloadUrl)
        assertEquals(DataResult.Success(expected), result)
        assertEquals(1, network.requests.size)
    }

    @Test
    fun `map missing in BeatSaver is not found`() = runTest {
        val result = repository.getMap(hash)

        assertEquals(DataResult.Failure(DataError.NotFound), result)
    }

    @Test
    fun `network failure is returned even when the map is known without links`() = runTest {
        database.mapDao().upsertMaps(listOf(testMap(hash).toEntity()))
        val failure = DataResult.Failure(DataError.Network)
        network.maps[hash] = failure

        val result = repository.getMap(hash)

        assertEquals(failure, result)
    }

    @Test
    fun `failed request is retried on the next call`() = runTest {
        network.maps[hash] = DataResult.Failure(DataError.Network)
        repository.getMap(hash)
        network.maps[hash] = DataResult.Success(beatSaverMap)

        val result = repository.getMap(hash)

        assertEquals(DataResult.Success(beatSaverMap.copy(hash = hash)), result)
    }

    @Test
    fun `a storage failure while caching does not hide the map from the network`() = runTest {
        network.maps[hash] = DataResult.Success(beatSaverMap)
        database.failWritesTo("maps")

        val result = repository.getMap(hash)

        assertEquals(DataResult.Success(beatSaverMap.copy(hash = hash)), result)
        assertEquals(1, log.warnings.size)
    }
}

/** BeatSaver с заранее заданными ответами по hash в нижнем регистре; чего нет — `NotFound`. */
internal class FakeBeatSaverDataSource : BeatSaverDataSource {
    val maps = mutableMapOf<String, DataResult<MapInfo>>()
    val requests = mutableListOf<String>()

    override suspend fun getMap(hash: String): DataResult<MapInfo> {
        requests += hash
        return maps[hash.lowercase()] ?: DataResult.Failure(DataError.NotFound)
    }
}
