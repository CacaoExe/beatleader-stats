package io.github.nahaichukplaton.blstats.core.database.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.DatabaseCacheStore
import io.github.nahaichukplaton.blstats.core.database.RoomDatabaseCacheStore
import io.github.nahaichukplaton.blstats.core.database.dao.CacheDao
import io.github.nahaichukplaton.blstats.core.database.dao.MapDao
import io.github.nahaichukplaton.blstats.core.database.dao.NotificationHistoryDao
import io.github.nahaichukplaton.blstats.core.database.dao.PlayerAwardsDao
import io.github.nahaichukplaton.blstats.core.database.dao.PlayerDao
import io.github.nahaichukplaton.blstats.core.database.dao.RankHistoryDao
import io.github.nahaichukplaton.blstats.core.database.dao.ScoreDao
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BlStatsDatabase =
        Room.databaseBuilder(context, BlStatsDatabase::class.java, BlStatsDatabase.NAME).build()

    @Provides
    fun providePlayerDao(database: BlStatsDatabase): PlayerDao = database.playerDao()

    @Provides
    fun provideRankHistoryDao(database: BlStatsDatabase): RankHistoryDao = database.rankHistoryDao()

    @Provides
    fun providePlayerAwardsDao(database: BlStatsDatabase): PlayerAwardsDao = database.playerAwardsDao()

    @Provides
    fun provideMapDao(database: BlStatsDatabase): MapDao = database.mapDao()

    @Provides
    fun provideCacheDao(database: BlStatsDatabase): CacheDao = database.cacheDao()

    @Provides
    fun provideNotificationHistoryDao(database: BlStatsDatabase): NotificationHistoryDao =
        database.notificationHistoryDao()

    @Provides
    fun provideScoreDao(database: BlStatsDatabase): ScoreDao = database.scoreDao()

    @Provides
    @Singleton
    fun provideDatabaseCacheStore(@ApplicationContext context: Context, database: BlStatsDatabase): DatabaseCacheStore {
        val main = context.getDatabasePath(BlStatsDatabase.NAME)
        return RoomDatabaseCacheStore(
            database = database,
            files = { listOf(main, File("${main.path}-wal"), File("${main.path}-shm")) },
            ioDispatcher = Dispatchers.IO,
        )
    }
}
