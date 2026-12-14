package io.github.nahaichukplaton.blstats.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.nahaichukplaton.blstats.core.database.dao.CacheClearDao
import io.github.nahaichukplaton.blstats.core.database.dao.CacheDao
import io.github.nahaichukplaton.blstats.core.database.dao.FollowedActivityDao
import io.github.nahaichukplaton.blstats.core.database.dao.MapDao
import io.github.nahaichukplaton.blstats.core.database.dao.NotificationHistoryDao
import io.github.nahaichukplaton.blstats.core.database.dao.PlayerAwardsDao
import io.github.nahaichukplaton.blstats.core.database.dao.PlayerDao
import io.github.nahaichukplaton.blstats.core.database.dao.RankHistoryDao
import io.github.nahaichukplaton.blstats.core.database.dao.ScoreDao
import io.github.nahaichukplaton.blstats.core.database.dao.ScoreListDao
import io.github.nahaichukplaton.blstats.core.database.entity.AchievementEntity
import io.github.nahaichukplaton.blstats.core.database.entity.BadgeEntity
import io.github.nahaichukplaton.blstats.core.database.entity.CacheStampEntity
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedPlayerEntity
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedScoreEntity
import io.github.nahaichukplaton.blstats.core.database.entity.MapEntity
import io.github.nahaichukplaton.blstats.core.database.entity.NotificationHistoryEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerAliasEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerClanEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PreviewWindowEntity
import io.github.nahaichukplaton.blstats.core.database.entity.RankHistoryEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreListEntryEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreListKeyEntity
import io.github.nahaichukplaton.blstats.core.database.entity.TopScoreEntryEntity

/** Кэш приложения — источник правды для UI. При изменении схемы поднимай версию и добавляй миграцию. */
@Database(
    entities = [
        PlayerEntity::class,
        PlayerClanEntity::class,
        PlayerAliasEntity::class,
        RankHistoryEntity::class,
        MapEntity::class,
        ScoreEntity::class,
        ScoreListEntryEntity::class,
        ScoreListKeyEntity::class,
        PreviewWindowEntity::class,
        FollowedPlayerEntity::class,
        FollowedScoreEntity::class,
        CacheStampEntity::class,
        TopScoreEntryEntity::class,
        BadgeEntity::class,
        AchievementEntity::class,
        NotificationHistoryEntity::class,
    ],
    version = 5,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
    exportSchema = true,
)
abstract class BlStatsDatabase : RoomDatabase() {
    abstract fun cacheClearDao(): CacheClearDao

    abstract fun playerDao(): PlayerDao

    abstract fun rankHistoryDao(): RankHistoryDao

    abstract fun playerAwardsDao(): PlayerAwardsDao

    abstract fun mapDao(): MapDao

    abstract fun scoreDao(): ScoreDao

    abstract fun scoreListDao(): ScoreListDao

    abstract fun followedActivityDao(): FollowedActivityDao

    abstract fun cacheDao(): CacheDao

    abstract fun notificationHistoryDao(): NotificationHistoryDao

    companion object {
        const val NAME = "blstats.db"
    }
}
