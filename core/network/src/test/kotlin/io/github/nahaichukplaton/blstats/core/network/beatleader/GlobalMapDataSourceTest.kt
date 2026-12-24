package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClan
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClanPp
import io.github.nahaichukplaton.blstats.core.network.NetworkFactory
import io.github.nahaichukplaton.blstats.core.network.TEST_USER_AGENT
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertFailure
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueJson
import io.github.nahaichukplaton.blstats.core.network.fixture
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
import java.io.File
import kotlin.time.Duration.Companion.seconds

/** Карта захватов: API отвечает редиректом на файл в хранилище с подписанной ссылкой. */
class GlobalMapDataSourceTest {
    @TempDir
    lateinit var cacheDir: File

    private val api = MockWebServer()
    private val storage = MockWebServer()
    private lateinit var cache: Cache
    private lateinit var network: TestNetwork
    private lateinit var dataSource: ClanDataSource

    @BeforeEach
    fun setUp() {
        api.start()
        storage.start()
        cache = NetworkFactory.httpCache(cacheDir)
        network = TestNetwork(api, cache)
        dataSource = network.clans
    }

    @AfterEach
    fun tearDown() {
        cache.close()
        api.close()
        storage.close()
    }

    private fun enqueueRedirect(signature: String) {
        api.enqueueEmpty(302, "Location" to storage.url("/").toString() + signedPath(signature))
    }

    private fun signedPath(signature: String) =
        "global-map-file.json?X-Amz-Expires=300&X-Amz-Credential=key%2F20261224%2Fauto&X-Amz-Signature=$signature"

    /** Хранилище присылает валидаторы, поэтому без `no-store` ответ попал бы в кэш. */
    private fun enqueueFile() {
        storage.enqueue(
            MockResponse.Builder()
                .addHeader("Content-Type", "application/json")
                .addHeader("ETag", "\"7a9e23c3\"")
                .addHeader("Last-Modified", "Wed, 21 Oct 2015 07:28:00 GMT")
                .body(fixture("beatleader/clans_globalmap.json"))
                .build(),
        )
    }

    @Test
    fun `the redirect is followed with the signed link intact`() = runTest {
        enqueueRedirect("abc")
        enqueueFile()

        val map = dataSource.getGlobalMap().assertSuccess()

        assertEquals("/clans/globalmap", api.takeRequest().target)
        val request = storage.takeRequest()
        assertEquals("/" + signedPath("abc"), request.target)
        assertEquals(TEST_USER_AGENT, request.headers["User-Agent"])
        assertEquals(listOf("100991", "100e751", "1216291"), map.points.map { it.leaderboardId })
    }

    @Test
    fun `points and clans are mapped`() = runTest {
        enqueueRedirect("abc")
        enqueueFile()

        val map = dataSource.getGlobalMap().assertSuccess()

        val point = map.points.first()
        assertEquals("https://eu.cdn.beatsaver.com/a03d474f37137e0db7fd0d58be1d97d8458e8ae5.jpg", point.coverUrl)
        assertEquals(12.256893, point.stars!!, 1e-9)
        assertEquals(false, point.isTie)
        assertEquals(
            listOf(GlobalMapClanPp(461, 2879.086), GlobalMapClanPp(284, 2730.4226), GlobalMapClanPp(152, 2581.7612)),
            point.clans,
        )
        assertEquals(GlobalMapClan(152, "BSC", "#f9db06", 1671.9534, 1849.6453), map.clans.first())
        assertEquals(GlobalMapClan(57340, "CATT", "#0400ff", 0.0, 0.0), map.clans.last())
    }

    @Test
    fun `a tie is mapped and missing fields use defaults`() = runTest {
        api.enqueueJson(
            """{"points": [{"leaderboardId": "a", "coverImage": null, "stars": null, "tie": true, "clans": null}],
                "clans": [{"id": 1, "tag": "T", "color": null}]}""",
        )

        val map = dataSource.getGlobalMap().assertSuccess()

        val point = map.points.single()
        assertTrue(point.isTie)
        assertEquals(null, point.coverUrl)
        assertEquals(null, point.stars)
        assertTrue(point.clans.isEmpty())
        assertEquals(GlobalMapClan(1, "T", null, 0.0, 0.0), map.clans.single())
    }

    @Test
    fun `the file is not cached and every request takes a fresh link`() = runTest {
        listOf("first", "second").forEach { signature ->
            enqueueRedirect(signature)
            enqueueFile()
            dataSource.getGlobalMap().assertSuccess()
        }

        assertEquals(2, api.requestCount)
        assertEquals("/" + signedPath("first"), storage.takeRequest().target)
        assertEquals("/" + signedPath("second"), storage.takeRequest().target)
        assertEquals(0, cache.writeSuccessCount())
    }

    @Test
    fun `broken points and clans are skipped`() = runTest {
        api.enqueueJson(
            """{"points": [{"leaderboardId": null, "stars": 1.0},
                           {"leaderboardId": "a", "clans": [{"id": null, "pp": 2.0}, {"id": 1, "pp": 1.0}]}],
                "clans": [{"id": null, "tag": "X"}, {"id": 2, "tag": null}, {"id": 3}, {"id": 1, "tag": "T"}]}""",
        )

        val map = dataSource.getGlobalMap().assertSuccess()

        assertEquals("a", map.points.single().leaderboardId)
        assertEquals(listOf(GlobalMapClanPp(1, 1.0)), map.points.single().clans)
        assertEquals(listOf("T"), map.clans.map { it.tag })
    }

    @Test
    fun `a rate limited storage is retried with a fresh link`() = runTest {
        enqueueRedirect("first")
        storage.enqueueEmpty(429, "Retry-After" to "2")
        enqueueRedirect("second")
        enqueueFile()

        assertEquals(3, dataSource.getGlobalMap().assertSuccess().points.size)

        assertEquals(listOf(2.seconds), network.sleeps)
        assertEquals("/" + signedPath("first"), storage.takeRequest().target)
        assertEquals("/" + signedPath("second"), storage.takeRequest().target)
    }

    @Test
    fun `an expired link is a failure`() = runTest {
        enqueueRedirect("old")
        storage.enqueueEmpty(403)

        assertEquals(DataError.Unknown("HTTP 403"), dataSource.getGlobalMap().assertFailure())
    }
}
