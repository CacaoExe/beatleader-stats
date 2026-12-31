package io.github.nahaichukplaton.blstats.core.network

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.ClanDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.EventDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapCatalogDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapLeaderboardDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.PlayerAwardsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitBeatLeaderDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitClanDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitEventDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitMapCatalogDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitMapLeaderboardDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitPlayerAwardsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitScoreStatsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.ScoreStatsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.BeatSaverDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.MapArchiveDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.OkHttpMapArchiveDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.RetrofitBeatSaverDataSource
import io.github.nahaichukplaton.blstats.core.network.http.RateLimitInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.fail
import retrofit2.create
import kotlin.time.Duration

internal const val TEST_USER_AGENT = "BeatLeaderStatsAndroid/test"

/** Читает JSON-фикстуру из `src/test/resources/`. */
internal fun fixture(path: String): String =
    checkNotNull(object {}.javaClass.classLoader?.getResourceAsStream(path)) { "Fixture not found: $path" }
        .bufferedReader()
        .use { it.readText() }

internal fun <T> DataResult<T>.assertSuccess(): T = when (this) {
    is DataResult.Success -> data
    is DataResult.Failure -> fail("Expected success but was $error")
}

internal fun DataResult<*>.assertFailure(): DataError = when (this) {
    is DataResult.Success -> fail("Expected failure but was $data")
    is DataResult.Failure -> error
}

internal fun MockWebServer.enqueueJson(body: String, code: Int = 200) {
    enqueue(MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build())
}

internal fun MockWebServer.enqueueFixture(path: String, code: Int = 200) = enqueueJson(fixture(path), code)

internal fun MockWebServer.enqueueEmpty(code: Int, vararg headers: Pair<String, String>) {
    val response = MockResponse.Builder().code(code)
    headers.forEach { (name, value) -> response.addHeader(name, value) }
    enqueue(response.build())
}

/** HTTP-клиент как в приложении, но паузы backoff не ждут, а записываются в [sleeps]. */
internal class TestNetwork(server: MockWebServer, cache: Cache? = null) {
    val sleeps = mutableListOf<Duration>()

    private val client: OkHttpClient = NetworkFactory.okHttpClient(
        userAgent = TEST_USER_AGENT,
        loggingEnabled = false,
        rateLimitInterceptor = RateLimitInterceptor(sleep = { sleeps += it }),
        cache = cache,
    )
    private val retrofit = NetworkFactory.retrofit(server.url("/").toString(), client, NetworkFactory.json())

    val beatLeader: BeatLeaderDataSource = RetrofitBeatLeaderDataSource(retrofit.create())
    val mapLeaderboards: MapLeaderboardDataSource = RetrofitMapLeaderboardDataSource(retrofit.create())
    val playerAwards: PlayerAwardsDataSource = RetrofitPlayerAwardsDataSource(retrofit.create())
    val clans: ClanDataSource = RetrofitClanDataSource(retrofit.create())
    val mapCatalog: MapCatalogDataSource = RetrofitMapCatalogDataSource(retrofit.create())
    val events: EventDataSource = RetrofitEventDataSource(retrofit.create())
    val beatSaver: BeatSaverDataSource = RetrofitBeatSaverDataSource(retrofit.create())
    val scoreStats: ScoreStatsDataSource = RetrofitScoreStatsDataSource(retrofit.create())

    fun mapArchive(ioDispatcher: CoroutineDispatcher): MapArchiveDataSource =
        OkHttpMapArchiveDataSource(client, ioDispatcher)
}
