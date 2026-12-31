package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.EventRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Ключ выбранной вкладки в `SavedStateHandle`. */
private const val KeyTab = "tab"

enum class EventTab { Players, Maps }

/**
 * @property endsAt `null`, если срок не указан.
 * @property scoreUnit в чём измеряется результат участников.
 * @property description готовый текст, может быть пустым.
 * @property now когда экран показали: от этого зависит, идёт событие или прошло.
 */
data class EventUiState(
    val name: String,
    val now: Instant,
    val imageUrl: String? = null,
    val endsAt: Instant? = null,
    val scoreUnit: EventScoreUnit = EventScoreUnit.Pp,
    val description: String = "",
    val tab: EventTab = EventTab.Players,
)

sealed interface EventEvent {
    /** Экран показали, в том числе после возврата. */
    data object Started : EventEvent
    data class TabSelected(val tab: EventTab) : EventEvent

    /** Нажатия, которые обрабатывает навигация. */
    data class OpenPlayer(val playerId: String) : EventEvent
    data class OpenMap(val map: BeatMap) : EventEvent
    data class OpenLink(val url: String) : EventEvent
}

@HiltViewModel
class EventViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val events: EventRepository,
    private val catalog: MapCatalogRepository,
    private val clock: Clock,
) : ViewModel() {
    private val id: Int = checkNotNull(savedStateHandle[EventDestination.ARG_ID])
    private val playlistId: Int? = savedStateHandle.get<Int>(EventDestination.ARG_PLAYLIST_ID)?.takeIf { it > 0 }

    private val _uiState = MutableStateFlow(
        EventUiState(
            name = savedStateHandle[EventDestination.ARG_NAME] ?: "",
            now = clock.instant(),
            imageUrl = savedStateHandle[EventDestination.ARG_IMAGE_URL],
            endsAt = savedStateHandle.get<Long>(EventDestination.ARG_ENDS_AT)
                ?.takeIf { it > 0 }
                ?.let(Instant::ofEpochSecond),
            scoreUnit = eventScoreUnitOf(savedStateHandle[EventDestination.ARG_SCORE_UNIT]),
            description = savedStateHandle[EventDestination.ARG_DESCRIPTION] ?: "",
            tab = EventTab.entries.firstOrNull { it.name == savedStateHandle.get<String>(KeyTab) } ?: EventTab.Players,
        ),
    )
    val uiState: StateFlow<EventUiState> = _uiState.asStateFlow()

    /** Списки создаются при первом показе своей вкладки: закрытая вкладка в сеть не ходит. */
    val participants: Flow<PagingData<EventParticipant>> by lazy {
        events.observeParticipants(id).cachedIn(viewModelScope)
    }

    /** `null`, если у события нет плейлиста с картами. */
    val maps: Flow<PagingData<BeatMap>>? by lazy {
        playlistId?.let { catalog.observePlaylistMaps(it).cachedIn(viewModelScope) }
    }

    fun onEvent(event: EventEvent) {
        when (event) {
            EventEvent.Started -> _uiState.update { it.copy(now = clock.instant()) }
            is EventEvent.TabSelected -> {
                savedStateHandle[KeyTab] = event.tab.name
                _uiState.update { it.copy(tab = event.tab) }
            }
            is EventEvent.OpenPlayer, is EventEvent.OpenMap, is EventEvent.OpenLink -> Unit
        }
    }
}
