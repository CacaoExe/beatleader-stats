package io.github.nahaichukplaton.blstats.core.network.beatsaver

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertFailure
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class MapArchiveDataSourceTest {
    private val server = MockWebServer()
    private lateinit var network: TestNetwork

    private val infoDat = """{"_version": "2.0.0", "_previewStartTime": 31.5, "_previewDuration": 9}"""
    private val expected = PreviewWindow(start = 31.5.seconds, duration = 9.seconds)

    /** Несжимаемые данные заметно больше хвоста, который читает источник. */
    private val song = Random(seed = 1).nextBytes(200_000)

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
    fun `preview window is read from the tail without downloading the whole archive`() = runTest {
        val archive = serve(zip("song.egg" to song, "Info.dat" to infoDat.toByteArray()))

        val window = dataSource().getPreviewWindow(archiveUrl()).assertSuccess()

        assertEquals(expected, window)
        assertTrue(archive.bytesServed < 20_000) { "Served ${archive.bytesServed} bytes" }
    }

    @Test
    fun `Info dat name is matched ignoring case`() = runTest {
        serve(zip("song.egg" to song, "info.DAT" to infoDat.toByteArray()))

        assertEquals(expected, dataSource().getPreviewWindow(archiveUrl()).assertSuccess())
    }

    @Test
    fun `Info dat stored without compression is read`() = runTest {
        serve(zip("song.egg" to song, "Info.dat" to infoDat.toByteArray(), stored = true))

        assertEquals(expected, dataSource().getPreviewWindow(archiveUrl()).assertSuccess())
    }

    @Test
    fun `whole archive is streamed when the server ignores Range`() = runTest {
        val archive = serve(
            zip("song.egg" to song, "Info.dat" to infoDat.toByteArray()),
            requestsIgnoringRange = Int.MAX_VALUE,
        )

        val window = dataSource().getPreviewWindow(archiveUrl()).assertSuccess()

        assertEquals(expected, window)
        assertEquals(2, archive.requestCount)
    }

    @Test
    fun `tail is read on retry when the first response ignores Range`() = runTest {
        // Так ведёт себя CDN BeatSaver, пока архива нет в его кэше.
        val archive = serve(zip("song.egg" to song, "Info.dat" to infoDat.toByteArray()), requestsIgnoringRange = 1)

        val window = dataSource().getPreviewWindow(archiveUrl()).assertSuccess()

        assertEquals(expected, window)
        assertEquals(1, archive.fullResponses)
        assertEquals(3, archive.requestCount)
    }

    @Test
    fun `whole archive is streamed when Info dat is not in the tail`() = runTest {
        serve(zip("Info.dat" to infoDat.toByteArray(), "song.egg" to song))

        assertEquals(expected, dataSource().getPreviewWindow(archiveUrl()).assertSuccess())
    }

    @Test
    fun `archive without Info dat is Unknown`() = runTest {
        serve(zip("song.egg" to song, "cover.jpg" to ByteArray(100)))

        val error = dataSource().getPreviewWindow(archiveUrl()).assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `Info dat that is not json is Unknown`() = runTest {
        serve(zip("Info.dat" to "oops".toByteArray()))

        val error = dataSource().getPreviewWindow(archiveUrl()).assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `response that is not a zip is Unknown`() = runTest {
        serve(Random(seed = 2).nextBytes(50_000))

        val error = dataSource().getPreviewWindow(archiveUrl()).assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `missing archive is NotFound`() = runTest {
        server.enqueueEmpty(code = 404)

        assertEquals(DataResult.Failure(DataError.NotFound), dataSource().getPreviewWindow(archiveUrl()))
    }

    @Test
    fun `rate limit that outlasts the retries is RateLimited`() = runTest {
        repeat(4) { server.enqueueEmpty(code = 429, "Retry-After" to "2") }

        val result = dataSource().getPreviewWindow(archiveUrl())

        assertEquals(DataResult.Failure(DataError.RateLimited(retryAfter = 2.seconds)), result)
    }

    @Test
    fun `unreachable server is Network`() = runTest {
        val url = archiveUrl()
        server.close()

        assertEquals(DataResult.Failure(DataError.Network), dataSource().getPreviewWindow(url))
    }

    @Test
    fun `malformed url is Unknown`() = runTest {
        val error = dataSource().getPreviewWindow("not a url").assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    // region Отмена

    @Test
    fun `cancelling while the body is read stops the download`() = runBlocking {
        // Архив отдаётся медленно (около 25 с), Info.dat в конце: источник читает тело потоком.
        val bigSong = Random(seed = 3).nextBytes(2_000_000)
        val archive = Throttled(zip("song.egg" to bigSong, "Info.dat" to infoDat.toByteArray()))
        server.dispatcher = archive
        val bodyRead = CompletableDeferred<Unit>()
        val client = clientSignallingBodyRead { bodyRead.complete(Unit) }
        val dataSource = OkHttpMapArchiveDataSource(client, Dispatchers.IO)

        val job = async { dataSource.getPreviewWindow(archiveUrl()) }
        withTimeout(WAIT_LIMIT) { bodyRead.await() }

        assertCancelsQuickly(job)
    }

    @Test
    fun `cancelling while waiting for the headers does not wait for the server`() = runBlocking {
        val archive = Throttled(ByteArray(0), headersDelay = 30.seconds)
        server.dispatcher = archive
        val dataSource = network.mapArchive(Dispatchers.IO)

        val job = async { dataSource.getPreviewWindow(archiveUrl()) }
        withTimeout(WAIT_LIMIT) { archive.firstRequest.await() }

        assertCancelsQuickly(job)
    }

    @Test
    fun `no request is sent after the cancellation`() = runBlocking {
        // Сервер держит ответ на первый запрос, пока тест не отменит корутину и не дождётся её завершения.
        // Без отмены корутина не завершилась бы, а следом за ответом ушёл бы повторный запрос.
        val gate = CountDownLatch(1)
        val archive = Throttled(zip("Info.dat" to infoDat.toByteArray()), gate = gate)
        server.dispatcher = archive
        val dataSource = network.mapArchive(Dispatchers.IO)

        try {
            val job = async { dataSource.getPreviewWindow(archiveUrl()) }
            withTimeout(WAIT_LIMIT) { archive.firstRequest.await() }
            assertCancelsQuickly(job)
        } finally {
            gate.countDown()
        }

        assertEquals(1, archive.requestCount)
    }

    private suspend fun assertCancelsQuickly(job: Job) {
        val started = TimeSource.Monotonic.markNow()
        withTimeout(WAIT_LIMIT) { job.cancelAndJoin() }
        assertTrue(started.elapsedNow() < CANCEL_LIMIT) { "Cancelling took ${started.elapsedNow()}" }
    }

    /** Клиент, который сообщает, что источник начал читать тело ответа. */
    private fun clientSignallingBodyRead(onRead: () -> Unit): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val response = chain.proceed(chain.request())
            val body = response.body
            val source = object : ForwardingSource(body.source()) {
                override fun read(sink: Buffer, byteCount: Long): Long {
                    onRead()
                    return super.read(sink, byteCount)
                }
            }.buffer()
            response.newBuilder().body(source.asResponseBody(body.contentType(), body.contentLength())).build()
        }
        .build()

    // endregion

    private fun TestScope.dataSource(): MapArchiveDataSource =
        network.mapArchive(StandardTestDispatcher(testScheduler))

    private fun archiveUrl(): String = server.url("/abc.zip").toString()

    private fun serve(bytes: ByteArray, requestsIgnoringRange: Int = 0): ArchiveDispatcher =
        ArchiveDispatcher(bytes, requestsIgnoringRange).also { server.dispatcher = it }

    private fun zip(vararg entries: Pair<String, ByteArray>, stored: Boolean = false): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, data) ->
                val entry = if (stored) storedEntry(name, data) else ZipEntry(name)
                zip.putNextEntry(entry)
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun storedEntry(name: String, data: ByteArray): ZipEntry = ZipEntry(name).apply {
        method = ZipEntry.STORED
        size = data.size.toLong()
        compressedSize = data.size.toLong()
        crc = CRC32().apply { update(data) }.value
    }
}

private val WAIT_LIMIT = 10.seconds
private val CANCEL_LIMIT = 3.seconds
private val GATE_LIMIT = 5.seconds

/**
 * На любой запрос отвечает `200` и [bytes] медленно (около 80 КБ/с), после [headersDelay].
 *
 * Если задан [gate], ответ ждёт его открытия, но не дольше [GATE_LIMIT].
 */
private class Throttled(
    private val bytes: ByteArray,
    private val headersDelay: Duration = Duration.ZERO,
    private val gate: CountDownLatch? = null,
) : Dispatcher() {
    private val requests = AtomicInteger()
    val firstRequest = CompletableDeferred<Unit>()
    val requestCount: Int get() = requests.get()

    override fun dispatch(request: RecordedRequest): MockResponse {
        requests.incrementAndGet()
        firstRequest.complete(Unit)
        gate?.await(GATE_LIMIT.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        return MockResponse.Builder()
            .code(200)
            .headersDelay(headersDelay.inWholeMilliseconds, TimeUnit.MILLISECONDS)
            .throttleBody(8 * 1024, 100, TimeUnit.MILLISECONDS)
            .body(Buffer().write(bytes))
            .build()
    }
}

/**
 * Отдаёт [bytes] как CDN BeatSaver: явный диапазон `bytes=a-b` — `206`, без Range — файл целиком.
 *
 * Первые [requestsIgnoringRange] запросов получают файл целиком, даже если просили диапазон.
 */
private class ArchiveDispatcher(
    private val bytes: ByteArray,
    private val requestsIgnoringRange: Int,
) : Dispatcher() {
    private val served = CopyOnWriteArrayList<Int>()
    private val received = AtomicInteger()

    val bytesServed: Int get() = served.sum()
    val requestCount: Int get() = served.size
    val fullResponses: Int get() = served.count { it == bytes.size }

    override fun dispatch(request: RecordedRequest): MockResponse {
        val number = received.incrementAndGet()
        val range = request.headers["Range"]
            ?.takeIf { number > requestsIgnoringRange }
            ?.let { Regex("""bytes=(\d+)-(\d+)""").matchEntire(it) }
        return if (range == null) {
            served += bytes.size
            MockResponse.Builder().code(200).body(Buffer().write(bytes)).build()
        } else {
            val from = range.groupValues[1].toInt()
            val to = range.groupValues[2].toInt().coerceAtMost(bytes.lastIndex)
            served += to - from + 1
            MockResponse.Builder()
                .code(206)
                .addHeader("Content-Range", "bytes $from-$to/${bytes.size}")
                .body(Buffer().write(bytes, from, to - from + 1))
                .build()
        }
    }
}
