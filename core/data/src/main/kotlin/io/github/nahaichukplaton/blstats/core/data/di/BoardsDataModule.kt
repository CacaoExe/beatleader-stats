package io.github.nahaichukplaton.blstats.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.data.repository.EventRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MapLeaderboardRepository
import io.github.nahaichukplaton.blstats.core.data.repository.NetworkClanRepository
import io.github.nahaichukplaton.blstats.core.data.repository.NetworkEventRepository
import io.github.nahaichukplaton.blstats.core.data.repository.NetworkMapCatalogRepository
import io.github.nahaichukplaton.blstats.core.data.repository.NetworkMapLeaderboardRepository
import io.github.nahaichukplaton.blstats.core.data.repository.OfflineFirstPlayerAwardsRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerAwardsRepository
import javax.inject.Singleton

/** Привязки репозиториев значков, достижений, каталога карт, событий, лидербордов карт и кланов. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class BoardsDataModule {
    @Binds
    @Singleton
    abstract fun bindPlayerAwardsRepository(repository: OfflineFirstPlayerAwardsRepository): PlayerAwardsRepository

    @Binds
    @Singleton
    abstract fun bindMapLeaderboardRepository(repository: NetworkMapLeaderboardRepository): MapLeaderboardRepository

    @Binds
    @Singleton
    abstract fun bindClanRepository(repository: NetworkClanRepository): ClanRepository

    @Binds
    @Singleton
    abstract fun bindMapCatalogRepository(repository: NetworkMapCatalogRepository): MapCatalogRepository

    @Binds
    @Singleton
    abstract fun bindEventRepository(repository: NetworkEventRepository): EventRepository
}
