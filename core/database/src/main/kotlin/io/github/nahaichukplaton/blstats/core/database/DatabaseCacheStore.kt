package io.github.nahaichukplaton.blstats.core.database

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/** База как кэш: размер файлов на диске и полная очистка для экрана настроек. */
interface DatabaseCacheStore {
    suspend fun sizeBytes(): Long

    /** Удаляет кэш: данные из всех таблиц, кроме истории уведомлений (её очищает только пользователь). */
    suspend fun clear()
}

/**
 * @param files файлы базы на диске: сама база и журналы `-wal` и `-shm`; несуществующие дают 0.
 */
internal class RoomDatabaseCacheStore(
    private val database: BlStatsDatabase,
    private val files: () -> List<File>,
    private val ioDispatcher: CoroutineDispatcher,
) : DatabaseCacheStore {
    override suspend fun sizeBytes(): Long = withContext(ioDispatcher) { files().sumOf { it.length() } }

    override suspend fun clear() = withContext(ioDispatcher) {
        // Не clearAllTables: он стёр бы и историю уведомлений. Таблицы чистятся одной транзакцией, а истории
        // она не касается, так что запись из фоновой проверки не теряется и экран истории не мигает пустым.
        val tables = tablesToClear()
        database.withTransaction {
            val dao = database.cacheClearDao()
            // Как у clearAllTables: порядок удаления таблиц произвольный, внешние ключи проверяются при коммите.
            dao.deleteAll(SimpleSQLiteQuery("PRAGMA defer_foreign_keys = TRUE"))
            tables.forEach { dao.deleteAll(SimpleSQLiteQuery("DELETE FROM `$it`")) }
        }
        // Режим WAL: без сброса журнал остаётся размером с прежнюю базу после очистки.
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        Unit
    }

    /** Все таблицы Room, кроме служебных и истории уведомлений. */
    internal fun tablesToClear(): List<String> =
        database.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { c ->
            generateSequence { if (c.moveToNext()) c.getString(0) else null }.toList()
        }.filterNot { it in KeptTables || it.startsWith("sqlite_") }.sorted()

    private companion object {
        val KeptTables = setOf("notification_history", "android_metadata", "room_master_table")
    }
}
