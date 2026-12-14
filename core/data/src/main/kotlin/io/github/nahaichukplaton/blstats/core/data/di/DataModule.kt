package io.github.nahaichukplaton.blstats.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.data.repository.CacheRepository
import io.github.nahaichukplaton.blstats.core.data.repository.DataStoreListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.DataStoreMyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.DataStorePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.DataStoreThemeRepository
import io.github.nahaichukplaton.blstats.core.data.repository.FollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.LocalCacheRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MapRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.OfflineFirstFollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.data.repository.OfflineFirstMapRepository
import io.github.nahaichukplaton.blstats.core.data.repository.OfflineFirstPlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.OfflineFirstPreviewRepository
import io.github.nahaichukplaton.blstats.core.data.repository.OfflineFirstScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PreviewRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindPlayerRepository(repository: OfflineFirstPlayerRepository): PlayerRepository

    @Binds
    @Singleton
    abstract fun bindScoreRepository(repository: OfflineFirstScoreRepository): ScoreRepository

    @Binds
    @Singleton
    abstract fun bindMyProfileRepository(repository: DataStoreMyProfileRepository): MyProfileRepository

    @Binds
    @Singleton
    abstract fun bindCacheRepository(repository: LocalCacheRepository): CacheRepository

    @Binds
    @Singleton
    abstract fun bindMapRepository(repository: OfflineFirstMapRepository): MapRepository

    @Binds
    @Singleton
    abstract fun bindPreviewRepository(repository: OfflineFirstPreviewRepository): PreviewRepository

    @Binds
    @Singleton
    abstract fun bindThemeRepository(repository: DataStoreThemeRepository): ThemeRepository

    @Binds
    @Singleton
    abstract fun bindPinnedComparisonRepository(
        repository: DataStorePinnedComparisonRepository,
    ): PinnedComparisonRepository

    @Binds
    @Singleton
    abstract fun bindListPreferencesRepository(
        repository: DataStoreListPreferencesRepository,
    ): ListPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindFollowedActivityRepository(
        repository: OfflineFirstFollowedActivityRepository,
    ): FollowedActivityRepository
}
