package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import io.github.nahaichukplaton.blstats.core.database.entity.RankHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RankHistoryDao {
    /** История игрока от старых точек к новым. */
    @Query("SELECT * FROM rank_history WHERE playerId = :playerId ORDER BY timestamp ASC")
    abstract fun observeHistory(playerId: String): Flow<List<RankHistoryEntity>>

    /** Целиком заменяет историю игрока. */
    @Transaction
    open suspend fun replaceHistory(playerId: String, points: List<RankHistoryEntity>) {
        deleteHistory(playerId)
        insert(points)
    }

    @Query("DELETE FROM rank_history WHERE playerId = :playerId")
    protected abstract suspend fun deleteHistory(playerId: String)

    @Insert
    protected abstract suspend fun insert(points: List<RankHistoryEntity>)
}
