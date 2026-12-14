package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.nahaichukplaton.blstats.core.database.entity.CacheStampEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.database.entity.TopScoreEntryEntity

/** Время загрузки данных и закэшированный «топ» игрока для сравнения. */
@Dao
abstract class CacheDao {
    @Query("SELECT * FROM cache_stamps WHERE `key` = :key")
    abstract suspend fun getStamp(key: String): CacheStampEntity?

    @Upsert
    abstract suspend fun upsertStamp(stamp: CacheStampEntity)

    /** Скоры «топа» в порядке сервера; пусто, если топ не загружался. */
    @Transaction
    @Query(
        """
        SELECT scores.* FROM top_score_entries
        JOIN scores ON scores.id = top_score_entries.scoreId
        WHERE top_score_entries.playerId = :playerId
        ORDER BY top_score_entries.position ASC
        LIMIT :limit
        """,
    )
    abstract suspend fun getTop(playerId: String, limit: Int): List<ScoreWithMap>

    /** Заменяет «топ» игрока. Скоры должны быть сохранены раньше. */
    @Transaction
    open suspend fun replaceTop(playerId: String, scoreIds: List<Long>) {
        deleteTop(playerId)
        insertTop(scoreIds.mapIndexed { index, id -> TopScoreEntryEntity(playerId, index, id) })
    }

    @Query("DELETE FROM top_score_entries WHERE playerId = :playerId")
    protected abstract suspend fun deleteTop(playerId: String)

    @Upsert
    protected abstract suspend fun insertTop(entries: List<TopScoreEntryEntity>)
}
