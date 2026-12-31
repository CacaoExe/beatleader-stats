package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.feature.maps.component.holdRetry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Шапка страницы из строки списка: отдельного запроса плейлиста по ID нет. */
data class PlaylistHeader(val title: String, val owner: String, val description: String, val coverUrl: String?)

/** Сколько карт плейлиста знает BeatLeader. Заявленное в списке число может быть другим, его здесь нет. */
sealed interface PlaylistMapCount {
    data object Loading : PlaylistMapCount
    data class Loaded(val value: Int) : PlaylistMapCount

    /** Запрос не удался: число видно, только когда загружены все карты. */
    data object Unknown : PlaylistMapCount
}

data class PlaylistUiState(
    val header: PlaylistHeader,
    val mapCount: PlaylistMapCount = PlaylistMapCount.Loading,
)

sealed interface PlaylistEvent {
    /** Нажата карта; обрабатывается навигацией. */
    data class OpenMap(val map: BeatMap) : PlaylistEvent

    /** Нажата ссылка в описании; открывается вне приложения. */
    data class OpenLink(val url: String) : PlaylistEvent

    /** Повтор после ошибки: карты повторяет сам список, здесь — число карт, если его нет. */
    data object Retry : PlaylistEvent
}

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalog: MapCatalogRepository,
) : ViewModel() {
    private val playlistId: Int = checkNotNull(savedStateHandle[PlaylistDestination.ARG_ID])

    private val _uiState = MutableStateFlow(
        PlaylistUiState(
            header = PlaylistHeader(
                title = savedStateHandle[PlaylistDestination.ARG_TITLE] ?: "",
                owner = savedStateHandle[PlaylistDestination.ARG_OWNER] ?: "",
                description = cleanDescription(savedStateHandle[PlaylistDestination.ARG_DESCRIPTION] ?: ""),
                coverUrl = savedStateHandle[PlaylistDestination.ARG_COVER_URL],
            ),
        ),
    )
    val uiState: StateFlow<PlaylistUiState> = _uiState.asStateFlow()

    val maps: Flow<PagingData<BeatMap>> = catalog.observePlaylistMaps(playlistId).cachedIn(viewModelScope)

    /** Retry нажат, пока число ещё грузится: если этот запрос не удастся, его надо повторить. */
    private var retryRequested = false

    init {
        loadCount(isRetry = false)
    }

    fun onEvent(event: PlaylistEvent) {
        when (event) {
            is PlaylistEvent.OpenMap, is PlaylistEvent.OpenLink -> Unit
            PlaylistEvent.Retry -> when (_uiState.value.mapCount) {
                PlaylistMapCount.Unknown -> loadCount(isRetry = true)
                PlaylistMapCount.Loading -> retryRequested = true
                is PlaylistMapCount.Loaded -> Unit
            }
        }
    }

    private fun loadCount(isRetry: Boolean) {
        _uiState.update { it.copy(mapCount = PlaylistMapCount.Loading) }
        viewModelScope.launch {
            var result = holdRetry(isRetry) { catalog.getPlaylistMapCount(playlistId) }
            while (result is DataResult.Failure && retryRequested) {
                retryRequested = false
                result = catalog.getPlaylistMapCount(playlistId)
            }
            retryRequested = false
            val count = when (result) {
                is DataResult.Success -> PlaylistMapCount.Loaded(result.data)
                is DataResult.Failure -> PlaylistMapCount.Unknown
            }
            _uiState.update { it.copy(mapCount = count) }
        }
    }
}
