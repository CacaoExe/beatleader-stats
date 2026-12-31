package io.github.nahaichukplaton.blstats.feature.maps.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.feature.maps.component.holdRetry
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Шапка страницы: сначала из строки списка, потом из загруженной карты. */
data class MapHeader(val name: String, val author: String, val mapper: String, val coverUrl: String?)

sealed interface MapContent {
    data object Loading : MapContent
    data class Loaded(val map: BeatMap) : MapContent
    data class Failed(val error: DataError) : MapContent
}

data class MapUiState(val header: MapHeader, val content: MapContent = MapContent.Loading)

sealed interface MapEvent {
    /** Нажата сложность; обрабатывается навигацией. */
    data class OpenLeaderboard(val leaderboardId: String) : MapEvent
    data object Retry : MapEvent
}

@HiltViewModel
class MapViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalog: MapCatalogRepository,
) : ViewModel() {
    private val hash: String = checkNotNull(savedStateHandle[MapDestination.ARG_HASH])

    private val _uiState = MutableStateFlow(
        MapUiState(
            header = MapHeader(
                name = savedStateHandle[MapDestination.ARG_NAME] ?: "",
                author = savedStateHandle[MapDestination.ARG_AUTHOR] ?: "",
                mapper = savedStateHandle[MapDestination.ARG_MAPPER] ?: "",
                coverUrl = savedStateHandle[MapDestination.ARG_COVER_URL],
            ),
        ),
    )
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    init {
        load(isRetry = false)
    }

    fun onEvent(event: MapEvent) {
        when (event) {
            is MapEvent.OpenLeaderboard -> Unit
            // Второе нажатие, пока карта грузится, ничего не меняет.
            MapEvent.Retry -> if (_uiState.value.content is MapContent.Failed) load(isRetry = true)
        }
    }

    private fun load(isRetry: Boolean) {
        _uiState.update { it.copy(content = MapContent.Loading) }
        viewModelScope.launch {
            val result = holdRetry(isRetry) { catalog.getMap(hash) }
            _uiState.update { state ->
                when (result) {
                    is DataResult.Success -> MapUiState(result.data.header(), MapContent.Loaded(result.data))
                    is DataResult.Failure -> state.copy(content = MapContent.Failed(result.error))
                }
            }
        }
    }
}

private fun BeatMap.header() = MapHeader(info.name, info.author, info.mapper, info.coverUrl)
