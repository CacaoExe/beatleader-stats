package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreListEntryEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreListKeyEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap

/** Постраничные списки скоров. Запись идёт через `ScoreListStore`, который сохраняет страницу одной транзакцией. */
@Dao
interface ScoreListDao {
    /** Скоры списка в порядке сервера. */
    @Transaction
    @Query(
        """
        SELECT scores.* FROM score_list_entries
        JOIN scores ON scores.id = score_list_entries.scoreId
        WHERE score_list_entries.playerId = :playerId AND score_list_entries.sort = :sort
        GROUP BY scores.id
        ORDER BY MIN(score_list_entries.position) ASC
        """,
    )
    fun pagingSource(playerId: String, sort: String): PagingSource<Int, ScoreWithMap>

    /** Первые [limit] скоров списка в порядке сервера, без повторов. */
    @Transaction
    @Query(
        """
        SELECT scores.* FROM score_list_entries
        JOIN scores ON scores.id = score_list_entries.scoreId
        WHERE score_list_entries.playerId = :playerId AND score_list_entries.sort = :sort
        GROUP BY scores.id
        ORDER BY MIN(score_list_entries.position) ASC
        LIMIT :limit
        """,
    )
    suspend fun getScores(playerId: String, sort: String, limit: Int): List<ScoreWithMap>

    @Upsert
    suspend fun upsertEntries(entries: List<ScoreListEntryEntity>)

    @Query("DELETE FROM score_list_entries WHERE playerId = :playerId AND sort = :sort")
    suspend fun deleteEntries(playerId: String, sort: String)

    /** Удаляет записи всех поисковых списков игрока, кроме списка с ключом [keep]. */
    @Query(
        "DELETE FROM score_list_entries WHERE playerId = :playerId AND sort LIKE '%|search:%' AND sort != :keep",
    )
    suspend fun deleteOtherSearchEntries(playerId: String, keep: String)

    /** Удаляет ключи всех поисковых списков игрока, кроме списка с ключом [keep]. */
    @Query("DELETE FROM score_list_keys WHERE playerId = :playerId AND sort LIKE '%|search:%' AND sort != :keep")
    suspend fun deleteOtherSearchKeys(playerId: String, keep: String)

    /** `null`, если список ещё ни разу не загружался. */
    @Query("SELECT * FROM score_list_keys WHERE playerId = :playerId AND sort = :sort")
    suspend fun getKey(playerId: String, sort: String): ScoreListKeyEntity?

    @Upsert
    suspend fun upsertKey(key: ScoreListKeyEntity)
}
