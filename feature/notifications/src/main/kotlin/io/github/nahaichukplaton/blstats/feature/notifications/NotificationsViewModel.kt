package io.github.nahaichukplaton.blstats.feature.notifications

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationHistoryRepository
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/**
 * Экран истории уведомлений. При открытии запоминает, когда историю смотрели в прошлый раз (записи новее
 * остаются подсвеченными, пока экран открыт), и отмечает всё просмотренным; отметка лежит в [SavedStateHandle],
 * чтобы подсветка пережила смерть процесса. Когда экран уходит с виду, отметка ставится снова: запись, которая
 * пришла, пока он был открыт, не должна зажигать точку на колокольчике.
 */
@HiltViewModel
class NotificationsViewModel internal constructor(
    private val history: NotificationHistoryRepository,
    settings: NotificationSettingsRepository,
    myProfile: MyProfileRepository,
    private val clock: Clock,
    private val savedState: SavedStateHandle,
    private val zone: () -> ZoneId,
) : ViewModel() {
    @Inject
    constructor(
        history: NotificationHistoryRepository,
        settings: NotificationSettingsRepository,
        myProfile: MyProfileRepository,
        clock: Clock,
        savedState: SavedStateHandle,
    ) : this(history, settings, myProfile, clock, savedState, { ZoneId.systemDefault() })

    /** `null`, пока отметка не прочитана; внутри — сама отметка (`null`: историю не открывали). */
    private val previousSeen = MutableStateFlow(restoreCapture())
    private val confirmingClear = MutableStateFlow(false)

    /** Меняется при каждом показе экрана: «сегодня» и часовой пояс пересчитываются. */
    private val clockTick = MutableStateFlow(0)

    /**
     * Сбор не останавливается, пока жив ViewModel. С `WhileSubscribed` состояние устарело бы, пока поверх открыты
     * настройки или поиск игрока: уведомления уже включили или профиль закрепили, а при возврате подсказка
     * мелькнула бы.
     */
    val uiState: StateFlow<NotificationsUiState> = combine(
        history.observe(),
        combine(settings.settings, myProfile.myPlayerId) { current, myId ->
            current.enabled to (current.hasActiveTypes && myId == null)
        },
        previousSeen,
        confirmingClear,
        clockTick,
    ) { records, (notificationsEnabled, showPinHint), capture, confirming, _ ->
        val zoneNow = zone()
        NotificationsUiState(
            isLoading = capture == null,
            today = clock.instant().atZone(zoneNow).toLocalDate(),
            days = groupByDay(records, capture?.seenAt, zoneNow),
            notificationsEnabled = notificationsEnabled,
            showPinHint = showPinHint,
            confirmingClear = confirming,
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, NotificationsUiState())

    init {
        viewModelScope.launch {
            if (previousSeen.value == null) {
                val seenAt = history.lastSeenAt()
                savedState[KeyPreviousSeen] = seenAt?.toEpochMilli() ?: NeverSeen
                previousSeen.value = Capture(seenAt)
            }
            history.markSeen(clock.instant())
        }
    }

    fun onEvent(event: NotificationsEvent) {
        when (event) {
            NotificationsEvent.ClearAllClicked -> confirmingClear.value = true
            NotificationsEvent.ClearAllDismissed -> confirmingClear.value = false
            NotificationsEvent.ClearAllConfirmed -> {
                confirmingClear.value = false
                viewModelScope.launch { history.clearAll() }
            }
            NotificationsEvent.Started -> clockTick.update { it + 1 }
            NotificationsEvent.Stopped -> viewModelScope.launch { history.markSeen(clock.instant()) }
            // Переходы делает Route.
            is NotificationsEvent.OpenScore, NotificationsEvent.OpenSettings, NotificationsEvent.FindPlayer -> Unit
        }
    }

    private fun restoreCapture(): Capture? {
        if (!savedState.contains(KeyPreviousSeen)) return null
        val millis = savedState.get<Long>(KeyPreviousSeen) ?: NeverSeen
        return Capture(if (millis == NeverSeen) null else Instant.ofEpochMilli(millis))
    }

    private data class Capture(val seenAt: Instant?)

    private companion object {
        const val KeyPreviousSeen = "previous_seen_at"
        const val NeverSeen = -1L
    }
}
