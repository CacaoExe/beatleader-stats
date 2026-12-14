package io.github.nahaichukplaton.blstats.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.background.BackgroundCheckStatus
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.data.repository.CacheRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val cacheRepository: CacheRepository,
    private val mediaCache: MediaCacheStore,
    private val themeRepository: ThemeRepository,
    private val notificationSettings: NotificationSettingsRepository,
    private val widgetPinner: WidgetPinner,
    checkStatus: BackgroundCheckStatus,
) : ViewModel() {
    private val cache = MutableStateFlow<CacheState>(CacheState.Loading)
    private val permissionDenied = MutableStateFlow(false)
    private val batteryOptimized = MutableStateFlow(false)

    private val baseState = combine(
        themeRepository.appearance,
        cache,
        notificationSettings.settings,
        permissionDenied,
        widgetPinner.pinRefused,
    ) { appearance, cache, notifications, denied, pinRefused ->
        SettingsUiState(
            theme = appearance.theme,
            buttonShape = appearance.buttonShape,
            cache = cache,
            notifications = notifications,
            notificationPermissionDenied = denied,
            widgetPinSupported = widgetPinner.isSupported,
            widgetPinFailed = pinRefused,
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        baseState,
        checkStatus.lastCheckAt,
        batteryOptimized,
    ) { base, lastCheckAt, optimized ->
        base.copy(lastCheckAt = lastCheckAt, batteryOptimized = optimized)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    init {
        refreshCacheSize()
    }

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.ThemeSelected -> viewModelScope.launch { themeRepository.setTheme(event.theme) }
            is SettingsEvent.ButtonShapeSelected ->
                viewModelScope.launch { themeRepository.setButtonShape(event.shape) }
            SettingsEvent.ClearCache -> clearCache()
            is SettingsEvent.NotificationsToggled -> toggleNotifications(event.enabled)
            is SettingsEvent.NotificationTypeToggled -> viewModelScope.launch {
                notificationSettings.setTypeEnabled(event.type, event.enabled)
            }
            is SettingsEvent.NotificationPermissionResult -> onPermissionResult(event.granted)
            SettingsEvent.AddWidget -> widgetPinner.startConfiguration(WidgetKind.Profile)
            SettingsEvent.AddCompareWidget -> widgetPinner.startConfiguration(WidgetKind.Compare)
            is SettingsEvent.BatteryOptimizationChecked -> batteryOptimized.value = event.optimized
            // Системные настройки открывает экран: ему нужен Context.
            SettingsEvent.OpenNotificationSettings, SettingsEvent.OpenBatterySettings -> Unit
            SettingsEvent.ScreenShown -> refreshCacheSize()
        }
    }

    private fun toggleNotifications(enabled: Boolean) {
        permissionDenied.value = false
        viewModelScope.launch { notificationSettings.setEnabled(enabled) }
    }

    private fun onPermissionResult(granted: Boolean) {
        permissionDenied.value = !granted
        viewModelScope.launch { notificationSettings.setEnabled(granted) }
    }

    private fun refreshCacheSize() {
        viewModelScope.launch {
            val size = cacheSizeBytes()
            // Пока идёт очистка, её итог важнее: старое измерение не должно его затереть.
            if (cache.value != CacheState.Clearing) cache.value = CacheState.Ready(size)
        }
    }

    private fun clearCache() {
        if (cache.value == CacheState.Clearing) return
        val sizeBefore = when (val state = cache.value) {
            is CacheState.Ready -> state.sizeBytes
            is CacheState.ClearFailed -> state.sizeBytes
            else -> 0L
        }
        cache.update { CacheState.Clearing }
        viewModelScope.launch {
            try {
                cacheRepository.clearCache()
                mediaCache.clear()
                cache.value = CacheState.Ready(settledCacheSize())
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                // Сбой очистки (например, базы) не должен ронять экран: показываем ошибку, повторить можно кнопкой.
                cache.value = CacheState.ClearFailed(sizeBefore)
            }
        }
    }

    /**
     * WebView удаляет свои файлы в фоне уже после `clearCache`, поэтому размер перемеряем,
     * пока он уменьшается, но не дольше нескольких секунд.
     */
    private suspend fun settledCacheSize(): Long {
        var size = cacheSizeBytes()
        repeat(MAX_SIZE_CHECKS) {
            delay(SIZE_CHECK_INTERVAL)
            val next = cacheSizeBytes()
            if (next >= size) return size
            size = next
        }
        return size
    }

    /** Данные (база и HTTP) плюс картинки и просмотрщик реплеев. */
    private suspend fun cacheSizeBytes(): Long = cacheRepository.cacheSizeBytes() + mediaCache.sizeBytes()

    private companion object {
        const val MAX_SIZE_CHECKS = 6
        val SIZE_CHECK_INTERVAL = 500.milliseconds
    }
}
