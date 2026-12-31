package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.EventRepository
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** @property now когда экран показали: от этого зависит, идёт событие или прошло. */
data class EventsUiState(val now: Instant)

sealed interface EventsEvent {
    /** Экран показали, в том числе после возврата. */
    data object Started : EventsEvent

    /** Нажато событие; обрабатывается навигацией. */
    data class OpenEvent(val event: BeatLeaderEvent) : EventsEvent
}

@HiltViewModel
class EventsViewModel @Inject constructor(
    repository: EventRepository,
    private val clock: Clock,
) : ViewModel() {
    private val _uiState = MutableStateFlow(EventsUiState(now = clock.instant()))
    val uiState: StateFlow<EventsUiState> = _uiState.asStateFlow()

    val events: Flow<PagingData<BeatLeaderEvent>> = repository.observeEvents().cachedIn(viewModelScope)

    fun onEvent(event: EventsEvent) {
        when (event) {
            EventsEvent.Started -> _uiState.update { it.copy(now = clock.instant()) }
            is EventsEvent.OpenEvent -> Unit
        }
    }
}
