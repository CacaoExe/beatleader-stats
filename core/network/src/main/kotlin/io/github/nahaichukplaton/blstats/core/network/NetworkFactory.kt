package io.github.nahaichukplaton.blstats.core.network

import io.github.nahaichukplaton.blstats.core.network.http.RateLimitInterceptor
import io.github.nahaichukplaton.blstats.core.network.http.UserAgentInterceptor
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File

/** Сборка HTTP-стека. Используется и Hilt-модулем, и тестами, чтобы они проверяли одну и ту же конфигурацию. */
internal object NetworkFactory {
    const val BEATLEADER_BASE_URL = "https://api.beatleader.com/"
    const val BEATSAVER_BASE_URL = "https://api.beatsaver.com/"
    const val SCORE_STATS_BASE_URL = "https://cdn.scorestats.beatleader.xyz/"

    private const val HTTP_CACHE_SIZE_BYTES = 10L * 1024 * 1024

    fun userAgent(version: String): String = "BeatLeaderStatsAndroid/$version"

    /** В ответах API много лишних и `null`-полей, см. docs/api-notes.md. */
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    /**
     * Дисковый HTTP-кэш в [directory]. Работает по заголовкам сервера: сейчас их присылает только CDN скорстатов
     * (`ETag`, `Last-Modified`), ответы API BeatLeader и BeatSaver в кэш не попадают, см. docs/api-notes.md.
     */
    fun httpCache(directory: File): Cache = Cache(directory, HTTP_CACHE_SIZE_BYTES)

    fun okHttpClient(
        userAgent: String,
        loggingEnabled: Boolean,
        rateLimitInterceptor: RateLimitInterceptor = RateLimitInterceptor(),
        cache: Cache? = null,
    ): OkHttpClient = OkHttpClient.Builder()
        .cache(cache)
        .addInterceptor(UserAgentInterceptor(userAgent))
        .addInterceptor(rateLimitInterceptor)
        .apply {
            if (loggingEnabled) {
                addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
            }
        }
        .build()

    fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
