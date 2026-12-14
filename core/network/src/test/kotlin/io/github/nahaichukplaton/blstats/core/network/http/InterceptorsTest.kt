package io.github.nahaichukplaton.blstats.core.network.http

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.network.TEST_USER_AGENT
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class InterceptorsTest {
    private val server = MockWebServer()
    private lateinit var network: TestNetwork

    private val playerId = "76561190000000001"

    @BeforeEach
    fun setUp() {
        server.start()
        network = TestNetwork(server)
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `every request carries the app user agent`() = runTest {
        server.enqueueFixture("beatleader/player.json")
        server.enqueueFixture("beatsaver/map_by_hash.json")
        server.enqueueEmpty(404)

        network.beatLeader.getPlayer(playerId)
        network.beatSaver.getMap("2dddd6672560cb2c1d4c689ff31b5ea58ef1641e")
        // Архив карты идёт тем же клиентом, но другим кодом: проверяем и его.
        network.mapArchive(StandardTestDispatcher(testScheduler)).getPreviewWindow(server.url("/abc.zip").toString())

        repeat(3) { assertEquals(TEST_USER_AGENT, server.takeRequest().headers["User-Agent"]) }
    }

    @Test
    fun `request is retried after 429 and succeeds`() = runTest {
        server.enqueueEmpty(code = 429)
        server.enqueueFixture("beatleader/player.json")

        val result = network.beatLeader.getPlayer(playerId)

        assertInstanceOf(DataResult.Success::class.java, result)
        assertEquals(2, server.requestCount)
        assertEquals(listOf(1.seconds), network.sleeps)
    }

    @Test
    fun `backoff doubles on every retry and gives up with RateLimited`() = runTest {
        repeat(4) { server.enqueueEmpty(code = 429) }

        val result = network.beatLeader.getPlayer(playerId)

        assertEquals(DataResult.Failure(DataError.RateLimited()), result)
        assertEquals(4, server.requestCount)
        assertEquals(listOf(1.seconds, 2.seconds, 4.seconds), network.sleeps)
    }

    @Test
    fun `Retry-After header sets the pause`() = runTest {
        server.enqueueEmpty(429, "Retry-After" to "3")
        server.enqueueFixture("beatleader/player.json")

        network.beatLeader.getPlayer(playerId)

        assertEquals(listOf(3.seconds), network.sleeps)
    }

    @Test
    fun `RateLimited carries Retry-After of the last response`() = runTest {
        repeat(4) { server.enqueueEmpty(429, "Retry-After" to "7") }

        val result = network.beatLeader.getPlayer(playerId)

        assertEquals(DataResult.Failure(DataError.RateLimited(retryAfter = 7.seconds)), result)
    }

    @Test
    fun `rate limit reset header sets the pause when Retry-After is absent`() {
        val now = Instant.parse("2026-11-13T12:00:00Z")
        val interceptor = RateLimitInterceptor(sleep = {}, now = { now })

        val pause = interceptor.pauseBeforeRetry(
            attempt = 0,
            retryAfterHeader = null,
            resetHeader = "2026-11-13T12:00:02.5000000Z",
        )

        assertEquals(2500.milliseconds, pause)
    }

    private fun sleepsAfterOk(vararg headers: Pair<String, String>): List<Duration> {
        val sleeps = mutableListOf<Duration>()
        val now = Instant.parse("2026-11-13T12:00:00Z")
        val client = OkHttpClient.Builder()
            .addInterceptor(RateLimitInterceptor(sleep = { sleeps += it }, now = { now }))
            .build()
        server.enqueueEmpty(200, *headers)
        client.newCall(Request.Builder().url(server.url("/")).build()).execute().close()
        return sleeps
    }

    @Test
    fun `waits for the reset when few requests are left`() {
        val sleeps = sleepsAfterOk(
            "X-Rate-Limit-Remaining" to "1",
            "X-Rate-Limit-Reset" to "2026-11-13T12:00:04Z",
        )

        assertEquals(listOf(4.seconds), sleeps)
    }

    @Test
    fun `does not wait while requests are left`() {
        val sleeps = sleepsAfterOk(
            "X-Rate-Limit-Remaining" to "30",
            "X-Rate-Limit-Reset" to "2026-11-13T12:00:04Z",
        )

        assertEquals(emptyList<Duration>(), sleeps)
        assertEquals(emptyList<Duration>(), sleepsAfterOk())
    }

    @Test
    fun `wait for the reset is capped`() {
        val sleeps = sleepsAfterOk(
            "X-Rate-Limit-Remaining" to "0",
            "X-Rate-Limit-Reset" to "2026-11-13T12:10:00Z",
        )

        assertEquals(listOf(RateLimitInterceptor.MAX_PAUSE), sleeps)
    }

    @Test
    fun `pause is capped and never negative`() {
        val now = Instant.parse("2026-11-13T12:00:00Z")
        val interceptor = RateLimitInterceptor(sleep = {}, now = { now })

        assertEquals(RateLimitInterceptor.MAX_PAUSE, interceptor.pauseBeforeRetry(0, retryAfterHeader = "600", null))
        assertEquals(
            1.seconds,
            interceptor.pauseBeforeRetry(0, retryAfterHeader = null, resetHeader = "2026-11-13T11:59:00Z"),
        )
        assertEquals(1.seconds, interceptor.pauseBeforeRetry(0, retryAfterHeader = "soon", resetHeader = "later"))
    }
}
