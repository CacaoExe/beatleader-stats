package io.github.nahaichukplaton.blstats.feature.settings

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import java.time.Instant

data class SettingsUiState(
    val theme: ThemeChoice = ThemeChoice.Saber,
    val buttonShape: ButtonShapeChoice = ButtonShapeChoice.Skewed,
    val cache: CacheState = CacheState.Loading,
    val notifications: NotificationSettings = NotificationSettings(),
    /** Система не дала разрешение на уведомления: показываем пояснение под переключателем. */
    val notificationPermissionDenied: Boolean = false,
    /** Лаунчер принимает запрос на постановку виджета; иначе показываем подсказку про ручную установку. */
    val widgetPinSupported: Boolean = false,
    /** Система отказалась принять запрос на постановку виджета: показываем подсказку заметнее. */
    val widgetPinFailed: Boolean = false,
    /** Когда фоновая проверка выполнялась в последний раз; `null`, пока её не было. */
    val lastCheckAt: Instant? = null,
    /** Приложение под экономией батареи: система может откладывать фоновые проверки, показываем подсказку. */
    val batteryOptimized: Boolean = false,
)

sealed interface CacheState {
    /** Размер ещё считается. */
    data object Loading : CacheState

    data class Ready(val sizeBytes: Long) : CacheState

    data object Clearing : CacheState

    /** Очистка не удалась (кэш остался прежним); повторить можно кнопкой. */
    data class ClearFailed(val sizeBytes: Long) : CacheState
}

sealed interface SettingsEvent {
    data class ThemeSelected(val theme: ThemeChoice) : SettingsEvent

    data class ButtonShapeSelected(val shape: ButtonShapeChoice) : SettingsEvent

    data object ClearCache : SettingsEvent

    /** Главный переключатель. Включать его без разрешения на уведомления нельзя: экран сперва спрашивает разрешение. */
    data class NotificationsToggled(val enabled: Boolean) : SettingsEvent

    data class NotificationTypeToggled(val type: NotificationType, val enabled: Boolean) : SettingsEvent

    /** Ответ на запрос разрешения (или проверка, что оно всё ещё есть): `false` выключает уведомления. */
    data class NotificationPermissionResult(val granted: Boolean) : SettingsEvent

    /** Кнопка «Add to home screen»: просим систему поставить виджет. */
    data object AddWidget : SettingsEvent

    /** Кнопка «Add compare widget»: то же для виджета сравнения. */
    data object AddCompareWidget : SettingsEvent

    /** Кнопка «Open settings» под пояснением об отказе: открывает системные настройки уведомлений приложения. */
    data object OpenNotificationSettings : SettingsEvent

    /** Экран снял ответ системы про экономию батареи (при каждом показе: пользователь мог сменить его в настройках). */
    data class BatteryOptimizationChecked(val optimized: Boolean) : SettingsEvent

    /** Кнопка «Allow background checks»: открывает системные настройки оптимизации батареи (нужен Context). */
    data object OpenBatterySettings : SettingsEvent

    /** Экран снова виден: размер кэша мог измениться, пока пользователь был на других вкладках. */
    data object ScreenShown : SettingsEvent
}
