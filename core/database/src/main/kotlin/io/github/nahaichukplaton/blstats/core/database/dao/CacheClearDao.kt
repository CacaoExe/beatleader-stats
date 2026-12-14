package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery

/** Выполняет `DELETE` по имени таблицы внутри транзакции Room (очистка кэша не трогает историю уведомлений). */
@Dao
interface CacheClearDao {
    @RawQuery
    suspend fun deleteAll(query: SupportSQLiteQuery): Int
}
