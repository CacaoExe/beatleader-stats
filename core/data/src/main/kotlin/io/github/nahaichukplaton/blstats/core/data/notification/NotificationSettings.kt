package io.github.nahaichukplaton.blstats.core.data.notification

import kotlinx.coroutines.flow.Flow

/** Вид уведомления: у каждого свой переключатель в настройках и свой канал в системе. */
enum class NotificationType {
    /** Подписанный игрок выложил новый скор. */
    NewScore,

    /** Подписанный игрок побил скор закреплённого игрока на той же карте. */
    BeatenScore,

    /** Новый скор подписанного игрока стал его лучшим по PP. */
    TopPpPlay,
}

/**
 * Настройки уведомлений.
 *
 * @property enabled главный переключатель, по умолчанию выключен.
 * @property types включённые виды; действуют, только когда [enabled]. По умолчанию включены все.
 */
data class NotificationSettings(
    val enabled: Boolean = false,
    val types: Set<NotificationType> = NotificationType.entries.toSet(),
) {
    /** Нужно ли присылать уведомления вида [type]. */
    fun isActive(type: NotificationType): Boolean = enabled && type in types

    /** Есть ли хотя бы один активный вид: иначе фоновая проверка подписок не нужна. */
    val hasActiveTypes: Boolean get() = enabled && types.isNotEmpty()
}

/** Настройки уведомлений в DataStore. */
interface NotificationSettingsRepository {
    val settings: Flow<NotificationSettings>

    /**
     * Включает или выключает уведомления. Смена состояния сбрасывает сохранённые отметки подписок
     * ([NotificationBaselineStore]): первая проверка после включения только запоминает текущее состояние.
     */
    suspend fun setEnabled(enabled: Boolean)

    suspend fun setTypeEnabled(type: NotificationType, enabled: Boolean)
}
