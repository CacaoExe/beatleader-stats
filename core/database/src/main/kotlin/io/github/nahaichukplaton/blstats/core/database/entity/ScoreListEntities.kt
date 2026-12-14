package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Место скора в одном из постраничных списков игрока.
 *
 * У каждого списка (игрок + сортировка) свой порядок: он повторяет порядок сервера, а не вычисляется
 * по всем закэшированным скорам. Иначе скоры, загруженные для «недавних», вклинивались бы в «топ».
 *
 * @property sort имя значения `ScoreSort`.
 * @property position позиция в списке с 0.
 */
@Entity(
    tableName = "score_list_entries",
    primaryKeys = ["playerId", "sort", "position"],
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
data class ScoreListEntryEntity(
    val playerId: String,
    val sort: String,
    val position: Int,
    val scoreId: Long,
)

/**
 * Состояние догрузки списка.
 *
 * @property nextPage номер следующей страницы; `null` — список загружен до конца.
 */
@Entity(tableName = "score_list_keys", primaryKeys = ["playerId", "sort"])
data class ScoreListKeyEntity(
    val playerId: String,
    val sort: String,
    val nextPage: Int?,
)
