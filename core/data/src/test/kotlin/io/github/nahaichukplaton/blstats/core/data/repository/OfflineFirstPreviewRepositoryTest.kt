package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.network.beatsaver.MapArchiveDataSource
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class OfflineFirstPreviewRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var maps: StubMapRepository
    private lateinit var archive: FakeMapArchiveDataSource
    private lateinit var repository: PreviewRepository
    private val log = RecordingDataLog()

    private val hash = "abcdef0123456789abcdef0123456789abcdef01"
    private val downloadUrl = "https://cdn.beatsaver.com/$hash.zip"
    private val window = PreviewWindow(start = 42.5.seconds, duration = 12.seconds)

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        maps = StubMapRepository(DataResult.Success(testMap(hash).copy(downloadUrl = downloadUrl)))
        archive = FakeMapArchiveDataSource()
        archive.windows[downloadUrl] = DataResult.Success(window)
        repository = OfflineFirstPreviewRepository(maps, archive, database.mapDao(), log)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `window is read from the archive of the map and stored`() = runTest {
        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Success(window), result)
        assertEquals(listOf(downloadUrl), archive.requests)
        assertEquals(42_500L, database.mapDao().getPreviewWindow(hash)?.startMillis)
    }

    @Test
    fun `stored window comes from the database without any request`() = runTest {
        repository.getPreviewWindow(hash)
        maps.result = DataResult.Failure(DataError.Network)
        archive.windows[downloadUrl] = DataResult.Failure(DataError.Network)

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Success(window), result)
        assertEquals(1, maps.requests.size)
        assertEquals(1, archive.requests.size)
    }

    @Test
    fun `hash case does not matter`() = runTest {
        repository.getPreviewWindow(hash.uppercase())

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Success(window), result)
        assertEquals(1, archive.requests.size)
    }

    @Test
    fun `window without duration is stored as is`() = runTest {
        val empty = PreviewWindow(start = Duration.ZERO, duration = Duration.ZERO)
        archive.windows[downloadUrl] = DataResult.Success(empty)
        repository.getPreviewWindow(hash)

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Success(empty), result)
        assertEquals(1, archive.requests.size)
    }

    @Test
    fun `map failure is returned without touching the archive`() = runTest {
        maps.result = DataResult.Failure(DataError.NotFound)

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Failure(DataError.NotFound), result)
        assertEquals(emptyList<String>(), archive.requests)
    }

    @Test
    fun `map without a download url is not found`() = runTest {
        maps.result = DataResult.Success(testMap(hash))

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Failure(DataError.NotFound), result)
        assertEquals(emptyList<String>(), archive.requests)
    }

    @Test
    fun `archive failure is returned and retried on the next call`() = runTest {
        archive.windows[downloadUrl] = DataResult.Failure(DataError.Network)
        val failed = repository.getPreviewWindow(hash)
        archive.windows[downloadUrl] = DataResult.Success(window)

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Failure(DataError.Network), failed)
        assertEquals(DataResult.Success(window), result)
    }

    @Test
    fun `a storage failure while caching does not hide the window from the archive`() = runTest {
        database.failWritesTo("preview_windows")

        val result = repository.getPreviewWindow(hash)

        assertEquals(DataResult.Success(window), result)
        assertEquals(1, log.warnings.size)
    }
}

/** [MapRepository], который на любой hash отвечает [result]. */
internal class StubMapRepository(var result: DataResult<MapInfo>) : MapRepository {
    val requests = mutableListOf<String>()

    override suspend fun getMap(hash: String): DataResult<MapInfo> {
        requests += hash
        return result
    }
}

/** Архивы с заранее заданными окнами по ссылке; чего нет — `NotFound`. */
internal class FakeMapArchiveDataSource : MapArchiveDataSource {
    val windows = mutableMapOf<String, DataResult<PreviewWindow>>()
    val requests = mutableListOf<String>()

    override suspend fun getPreviewWindow(downloadUrl: String): DataResult<PreviewWindow> {
        requests += downloadUrl
        return windows[downloadUrl] ?: DataResult.Failure(DataError.NotFound)
    }
}
