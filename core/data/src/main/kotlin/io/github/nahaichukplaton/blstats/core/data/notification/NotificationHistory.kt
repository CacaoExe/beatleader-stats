package io.github.nahaichukplaton.blstats.core.data.notification

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Запись истории уведомлений: что нашёл детектор, в том числе то, что не поместилось в лимит показа.
 *
 * @property scoreId скор подписанного игрока; один скор бывает в истории один раз.
 * @property difficulty числовое значение сложности из API (1, 3, 5, 7, 9), как у `Difficulty.apiValue`.
 * @property mineAccuracy точность и [minePp] PP скора закреплённого игрока, который побит; только у
 * [NotificationType.BeatenScore].
 * @property detectedAt когда проверка нашла скор; [scorePostedAt] — когда его выложил игрок.
 */
data class NotificationRecord(
    val id: Long,
    val type: NotificationType,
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
    val scorePostedAt: Instant,
    val detectedAt: Instant,
)

/**
 * История уведомлений. Срока хранения нет: очищает её только пользователь ([clearAll]).
 * Отметка «просмотрено» хранится в общем `DataStore<Preferences>`.
 */
interface NotificationHistoryRepository {
    /** Записи, свежие первыми. */
    fun observe(): Flow<List<NotificationRecord>>

    /** `true`, если есть запись, найденная позже последней отметки [markSeen]. */
    val hasUnread: Flow<Boolean>

    /** Время последней отметки [markSeen]; `null`, если история ещё ни разу не открывалась. */
    suspend fun lastSeenAt(): Instant?

    /** Записывает [alerts]; скор, который уже есть в истории, пропускается. */
    suspend fun record(alerts: List<NotificationAlert>, detectedAt: Instant)

    suspend fun clearAll()

    /** Отмечает всё найденное до [now] включительно просмотренным. */
    suspend fun markSeen(now: Instant)
}
