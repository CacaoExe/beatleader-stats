package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Запись истории уведомлений. Живёт сама по себе, без связей со `scores`: кэш скоров вытесняется, а история нет.
 *
 * @property type имя вида уведомления (`NotificationType.name`); сам тип живёт в `:core:data`.
 * @property scoreId ID скора подписанного игрока; уникален, чтобы один скор не попал в историю дважды.
 * @property difficulty числовое значение сложности из API (1, 3, 5, 7, 9), как в `scores`.
 * @property mineAccuracy и [minePp] скор закреплённого игрока, который побит; только у `BeatenScore`.
 * @property scorePostedAt и [detectedAt] unix-миллисекунды.
 */
@Entity(
    tableName = "notification_history",
    indices = [Index(value = ["scoreId"], unique = true), Index("detectedAt")],
)
data class NotificationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val scoreId: Long,
    val playerId: String,
    val playerName: String,
    val avatarUrl: String?,
    val leaderboardId: String,
    val mapName: String,
    val coverUrl: String?,
    val difficulty: Int,
    val mode: String,
    val accuracy: Double,
    val pp: Double,
    val mineAccuracy: Double?,
    val minePp: Double?,
    val scorePostedAt: Long,
    val detectedAt: Long,
)
