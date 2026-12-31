package io.github.nahaichukplaton.blstats.core.network.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.network.NetworkFactory
import io.github.nahaichukplaton.blstats.core.network.beatleader.ClanDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.EventDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapCatalogDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapLeaderboardDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.PlayerAwardsDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitClanDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitEventDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitMapCatalogDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitMapLeaderboardDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.RetrofitPlayerAwardsDataSource
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.create
import javax.inject.Singleton

/**
 * Источники каталога карт, событий, лидербордов карт, кланов, значков и достижений BeatLeader.
 * Клиент и JSON общие с [NetworkModule].
 */
@Module
@InstallIn(SingletonComponent::class)
internal object BoardsNetworkModule {
    @Provides
    @Singleton
    fun provideMapLeaderboardDataSource(client: OkHttpClient, json: Json): MapLeaderboardDataSource =
        RetrofitMapLeaderboardDataSource(
            NetworkFactory.retrofit(NetworkFactory.BEATLEADER_BASE_URL, client, json).create(),
        )

    @Provides
    @Singleton
    fun provideMapCatalogDataSource(client: OkHttpClient, json: Json): MapCatalogDataSource =
        RetrofitMapCatalogDataSource(
            NetworkFactory.retrofit(NetworkFactory.BEATLEADER_BASE_URL, client, json).create(),
        )

    @Provides
    @Singleton
    fun provideEventDataSource(client: OkHttpClient, json: Json): EventDataSource =
        RetrofitEventDataSource(NetworkFactory.retrofit(NetworkFactory.BEATLEADER_BASE_URL, client, json).create())

    @Provides
    @Singleton
    fun provideClanDataSource(client: OkHttpClient, json: Json): ClanDataSource =
        RetrofitClanDataSource(NetworkFactory.retrofit(NetworkFactory.BEATLEADER_BASE_URL, client, json).create())

    @Provides
    @Singleton
    fun providePlayerAwardsDataSource(client: OkHttpClient, json: Json): PlayerAwardsDataSource =
        RetrofitPlayerAwardsDataSource(
            NetworkFactory.retrofit(NetworkFactory.BEATLEADER_BASE_URL, client, json).create(),
        )
}
