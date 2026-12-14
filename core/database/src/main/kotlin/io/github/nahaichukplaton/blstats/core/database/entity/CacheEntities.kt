package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Когда данные с ключом [key] последний раз успешно загружены из сети.
 *
 * Ключи: `player:{id}`, `top:{id}:{count}`, `map:{id}:{hash}:{difficulty}:{mode}` (hash в нижнем регистре).
 *
 * @property loadedAt unix-миллисекунды загрузки.
 * @property empty ответ был «данных нет» (игрок карту не играл): в таблицах данных строки для него нет, а
 * повторять запрос до устаревания не нужно.
 */
@Entity(tableName = "cache_stamps")
data class CacheStampEntity(
    @PrimaryKey val key: String,
    val loadedAt: Long,
    val empty: Boolean = false,
)

/**
 * Место скора в «топе» игрока для сравнения: последний ответ `getTopScores`.
 *
 * Отдельно от списков экрана скоров (`score_list_entries`): у них свой порядок и свои ключи страниц.
 */
@Entity(
    tableName = "top_score_entries",
    primaryKeys = ["playerId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = ScoreEntity::class,
            parentColumns = ["id"],
            childColumns = ["scoreId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("scoreId")],
)
data class TopScoreEntryEntity(
    val playerId: String,
    val position: Int,
    val scoreId: Long,
)
