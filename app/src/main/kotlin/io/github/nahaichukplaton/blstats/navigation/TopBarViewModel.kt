package io.github.nahaichukplaton.blstats.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationHistoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Состояние верхней панели вне экрана: есть ли непросмотренные уведомления (точка на колокольчике). */
@HiltViewModel
class TopBarViewModel @Inject constructor(history: NotificationHistoryRepository) : ViewModel() {
    val hasUnreadNotifications: StateFlow<Boolean> = history.hasUnread
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(StopTimeoutMillis), false)

    private companion object {
        const val StopTimeoutMillis = 5_000L
    }
}
