package io.github.nahaichukplaton.blstats.core.network.http

import io.github.nahaichukplaton.blstats.core.network.NetworkFactory
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import io.github.nahaichukplaton.blstats.core.network.fixture
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class HttpCacheTest {
    @TempDir
    lateinit var cacheDir: File

    private val server = MockWebServer()
    private lateinit var cache: Cache
    private lateinit var network: TestNetwork

    private val scoreId = 35210741L

    @BeforeEach
    fun setUp() {
        server.start()
        cache = NetworkFactory.httpCache(cacheDir)
        network = TestNetwork(server, cache)
    }

    @AfterEach
    fun tearDown() {
        cache.close()
        server.close()
    }

    @Test
    fun `score stats are served from the cache on a repeated request`() = runTest {
        // Так отвечает CDN скорстатов: без Cache-Control, но с валидаторами.
        server.enqueue(cacheable(fixture("beatleader/scorestats.json")))

        val first = network.scoreStats.getScoreStats(scoreId).assertSuccess()
        val second = network.scoreStats.getScoreStats(scoreId).assertSuccess()

        assertEquals(first, second)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `cache store reports the size and clears the cached responses`() = runTest {
        val store = OkHttpCacheStore(cache, StandardTestDispatcher(testScheduler))
        server.enqueue(cacheable(fixture("beatleader/scorestats.json")))
        network.scoreStats.getScoreStats(scoreId).assertSuccess()

        assertTrue(store.sizeBytes() > 0)

        store.clear()
        server.enqueue(cacheable(fixture("beatleader/scorestats.json")))
        network.scoreStats.getScoreStats(scoreId).assertSuccess()

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `response without cache headers is requested again`() = runTest {
        // API BeatLeader не присылает ни Cache-Control, ни валидаторов.
        repeat(2) { server.enqueueFixture("beatleader/player.json") }

        repeat(2) { network.beatLeader.getPlayer("76561190000000001").assertSuccess() }

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `failed response is not served from the cache`() = runTest {
        server.enqueueEmpty(code = 500, "Last-Modified" to LONG_AGO)
        server.enqueue(cacheable(fixture("beatleader/scorestats.json")))

        network.scoreStats.getScoreStats(scoreId)
        network.scoreStats.getScoreStats(scoreId).assertSuccess()

        assertEquals(2, server.requestCount)
    }

    @Test
    fun `map archive is not written to the cache`() = runTest {
        // Сервер без Range отдаёт архив целиком: десятки мегабайт вытеснили бы из кэша всё остальное.
        val archive = zip("Info.dat" to """{"_previewStartTime": 12, "_previewDuration": 10}""")
        repeat(2) {
            server.enqueue(
                MockResponse.Builder()
                    .addHeader("Last-Modified", LONG_AGO)
                    .body(okio.Buffer().write(archive))
                    .build(),
            )
        }

        network.mapArchive(StandardTestDispatcher(testScheduler))
            .getPreviewWindow(server.url("/abc.zip").toString())
            .assertSuccess()

        assertEquals(0, cache.writeSuccessCount())
    }

    private fun cacheable(body: String): MockResponse = MockResponse.Builder()
        .addHeader("Content-Type", "application/json")
        .addHeader("ETag", "\"3c5527b1\"")
        .addHeader("Last-Modified", LONG_AGO)
        .body(body)
        .build()

    private fun zip(entry: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(entry.first))
            zip.write(entry.second.toByteArray())
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private companion object {
        /** Чем старше ответ, тем дольше OkHttp считает его свежим (10 % возраста). */
        const val LONG_AGO = "Wed, 21 Oct 2015 07:28:00 GMT"
    }
}
