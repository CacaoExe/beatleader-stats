package io.github.nahaichukplaton.blstats.core.network.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.network.BuildConfig
import io.github.nahaichukplaton.blstats.core.network.NetworkFactory
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitBeatLeaderDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitScoreStatsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.ScoreStatsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.BeatSaverDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.MapArchiveDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.OkHttpMapArchiveDataSource
import io.github.nahaichukplaton.blstats.core.network.beatsaver.RetrofitBeatSaverDataSource
import io.github.nahaichukplaton.blstats.core.network.http.HttpCacheStore
import io.github.nahaichukplaton.blstats.core.network.http.OkHttpCacheStore
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.create
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    private const val HTTP_CACHE_DIRECTORY = "http_cache"

    @Provides
    @Singleton
    fun provideJson(): Json = NetworkFactory.json()

    @Provides
    @Singleton
    fun provideHttpCache(@ApplicationContext context: Context): Cache =
        NetworkFactory.httpCache(File(context.cacheDir, HTTP_CACHE_DIRECTORY))

    @Provides
    @Singleton
    fun provideHttpCacheStore(cache: Cache): HttpCacheStore = OkHttpCacheStore(cache, Dispatchers.IO)

    /** Общий клиент: User-Agent, backoff при 429, дисковый кэш, логирование только в debug. */
    @Provides
    @Singleton
    fun provideOkHttpClient(cache: Cache): OkHttpClient = NetworkFactory.okHttpClient(
        userAgent = NetworkFactory.userAgent(BuildConfig.VERSION_NAME),
        loggingEnabled = BuildConfig.DEBUG,
        cache = cache,
    )

    @Provides
    @Singleton
    fun provideBeatLeaderDataSource(client: OkHttpClient, json: Json): BeatLeaderDataSource =
        RetrofitBeatLeaderDataSource(NetworkFactory.retrofit(NetworkFactory.BEATLEADER_BASE_URL, client, json).create())

    @Provides
    @Singleton
    fun provideScoreStatsDataSource(client: OkHttpClient, json: Json): ScoreStatsDataSource =
        RetrofitScoreStatsDataSource(
            NetworkFactory.retrofit(NetworkFactory.SCORE_STATS_BASE_URL, client, json).create(),
        )

    @Provides
    @Singleton
    fun provideBeatSaverDataSource(client: OkHttpClient, json: Json): BeatSaverDataSource =
        RetrofitBeatSaverDataSource(NetworkFactory.retrofit(NetworkFactory.BEATSAVER_BASE_URL, client, json).create())

    /** Архив читается блокирующим вводом-выводом, поэтому источнику нужен IO-диспетчер. */
    @Provides
    @Singleton
    fun provideMapArchiveDataSource(client: OkHttpClient): MapArchiveDataSource =
        OkHttpMapArchiveDataSource(client, Dispatchers.IO)
}
