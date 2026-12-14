package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import io.github.nahaichukplaton.blstats.core.database.entity.AchievementEntity
import io.github.nahaichukplaton.blstats.core.database.entity.BadgeEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PlayerAwardsDao {
    @Query("SELECT * FROM player_badges WHERE playerId = :playerId ORDER BY position")
    abstract fun observeBadges(playerId: String): Flow<List<BadgeEntity>>

    @Query("SELECT * FROM player_achievements WHERE playerId = :playerId ORDER BY position")
    abstract fun observeAchievements(playerId: String): Flow<List<AchievementEntity>>

    /** Целиком заменяет значки и достижения игрока в одной транзакции: подписчики не видят промежуточного состояния. */
    @Transaction
    open suspend fun replaceAwards(
        playerId: String,
        badges: List<BadgeEntity>,
        achievements: List<AchievementEntity>,
    ) {
        deleteBadges(playerId)
        deleteAchievements(playerId)
        insertBadges(badges)
        insertAchievements(achievements)
    }

    @Query("DELETE FROM player_badges WHERE playerId = :playerId")
    protected abstract suspend fun deleteBadges(playerId: String)

    @Query("DELETE FROM player_achievements WHERE playerId = :playerId")
    protected abstract suspend fun deleteAchievements(playerId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertBadges(badges: List<BadgeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertAchievements(achievements: List<AchievementEntity>)
}
