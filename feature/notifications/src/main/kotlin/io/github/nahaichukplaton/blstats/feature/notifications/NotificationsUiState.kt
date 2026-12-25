package io.github.nahaichukplaton.blstats.feature.notifications

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Строка истории. [isNew]: найдена позже предыдущего просмотра истории. */
data class NotificationRow(val record: NotificationRecord, val isNew: Boolean)

/** Записи одного дня, свежие первыми. */
data class DayGroup(val date: LocalDate, val rows: List<NotificationRow>)

/**
 * @property isLoading пока не прочитана отметка предыдущего просмотра и не пришёл первый список.
 * @property today сегодняшний день: от него зависят подписи «Today» и «Yesterday».
 * @property notificationsEnabled главный переключатель уведомлений в настройках.
 * @property profilePinned закреплён ли «мой профиль»: без него проверять некого, и новых уведомлений не будет.
 * @property confirmingClear открыт диалог подтверждения очистки.
 */
data class NotificationsUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.ofEpochDay(0),
    val days: List<DayGroup> = emptyList(),
    val notificationsEnabled: Boolean = true,
    val profilePinned: Boolean = true,
    val confirmingClear: Boolean = false,
) {
    val isEmpty: Boolean get() = days.isEmpty()

    /** Уведомления включены, но не придут, пока профиль не закреплён. */
    val showPinHint: Boolean get() = notificationsEnabled && !profilePinned
}

sealed interface NotificationsEvent {
    data class OpenScore(val scoreId: Long) : NotificationsEvent

    /** Кнопка пустого экрана при выключенных уведомлениях: открыть настройки приложения. */
    data object OpenSettings : NotificationsEvent

    /** Кнопка подсказки без закреплённого профиля: открыть поиск игрока. */
    data object FindPlayer : NotificationsEvent

    data object ClearAllClicked : NotificationsEvent

    data object ClearAllConfirmed : NotificationsEvent

    data object ClearAllDismissed : NotificationsEvent

    /** Экран стал видимым: часовой пояс и «сегодня» читаются заново. */
    data object Started : NotificationsEvent

    /** Экран ушёл с виду: всё найденное, пока он был открыт, отмечается просмотренным. */
    data object Stopped : NotificationsEvent
}

/**
 * Группирует записи по дням в часовом поясе [zone]; порядок записей и дней сохраняется (свежие первыми).
 *
 * @param previousSeenAt когда историю открывали в прошлый раз; записи новее него помечаются новыми.
 * `null` (ни разу не открывали) — новыми считаются все.
 */
fun groupByDay(records: List<NotificationRecord>, previousSeenAt: Instant?, zone: ZoneId): List<DayGroup> =
    records
        .map { NotificationRow(it, isNew = previousSeenAt == null || it.detectedAt > previousSeenAt) }
        .groupBy { it.record.detectedAt.atZone(zone).toLocalDate() }
        .map { (date, rows) -> DayGroup(date, rows) }
