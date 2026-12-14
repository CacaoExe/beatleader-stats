package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.nahaichukplaton.blstats.core.database.entity.NotificationHistoryEntity
import kotlinx.coroutines.flow.Flow

/** История уведомлений: всё, что нашёл детектор, в том числе то, что не поместилось в лимит показа. */
@Dao
interface NotificationHistoryDao {
    /** Все записи, свежие первыми. */
    @Query("SELECT * FROM notification_history ORDER BY detectedAt DESC, scorePostedAt DESC, id DESC")
    fun observeAll(): Flow<List<NotificationHistoryEntity>>

    /** Время самой свежей записи; `null`, пока история пуста. */
    @Query("SELECT MAX(detectedAt) FROM notification_history")
    fun observeLatestDetectedAt(): Flow<Long?>

    /** Скор, который уже есть в истории, пропускается. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entries: List<NotificationHistoryEntity>)

    @Query("DELETE FROM notification_history")
    suspend fun clear()
}
