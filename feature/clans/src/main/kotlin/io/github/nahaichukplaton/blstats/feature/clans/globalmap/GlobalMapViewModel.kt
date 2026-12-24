package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.feature.clans.holdRetry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface GlobalMapUiState {
    data object Loading : GlobalMapUiState

    /** Сервер ответил, но карт в ответе нет. */
    data object Empty : GlobalMapUiState

    data class Loaded(val layout: GlobalMapLayout) : GlobalMapUiState

    data class Failed(val error: DataError) : GlobalMapUiState
}

sealed interface GlobalMapEvent {
    /** Повторить загрузку после ошибки. */
    data object Retry : GlobalMapEvent

    /** Нажата точка карты; обрабатывается навигацией. */
    data class OpenMap(val leaderboardId: String) : GlobalMapEvent

    /** Нажата строка клана; обрабатывается навигацией. */
    data class OpenClan(val tag: String) : GlobalMapEvent
}

@HiltViewModel
class GlobalMapViewModel @Inject constructor(
    private val clans: ClanRepository,
    @LayoutDispatcher private val layoutDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _uiState = MutableStateFlow<GlobalMapUiState>(GlobalMapUiState.Loading)
    val uiState: StateFlow<GlobalMapUiState> = _uiState.asStateFlow()

    private var loading: Job? = null

    init {
        load()
    }

    fun onEvent(event: GlobalMapEvent) {
        when (event) {
            GlobalMapEvent.Retry -> load(isRetry = true)
            is GlobalMapEvent.OpenMap -> Unit
            is GlobalMapEvent.OpenClan -> Unit
        }
    }

    private fun load(isRetry: Boolean = false) {
        loading?.cancel()
        _uiState.value = GlobalMapUiState.Loading
        loading = viewModelScope.launch {
            _uiState.value = when (val result = holdRetry(isRetry) { clans.getGlobalMap() }) {
                is DataResult.Success -> {
                    val layout = withContext(layoutDispatcher) { layOutGlobalMap(result.data) }
                    if (layout.territories.isEmpty()) GlobalMapUiState.Empty else GlobalMapUiState.Loaded(layout)
                }
                is DataResult.Failure -> GlobalMapUiState.Failed(result.error)
            }
        }
    }
}
