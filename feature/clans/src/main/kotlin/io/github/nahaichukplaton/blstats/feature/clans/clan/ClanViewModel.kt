package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.model.CapturedMap
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ключ выбранной вкладки в `SavedStateHandle`. */
private const val KEY_TAB = "tab"

/** Вкладки экрана клана. */
enum class ClanTab { Members, Maps }

/** Шапка клана. */
sealed interface ClanHeader {
    data object Loading : ClanHeader

    data class Loaded(val details: ClanDetails) : ClanHeader

    data class Failed(val error: DataError) : ClanHeader
}

data class ClanUiState(
    val tag: String,
    val header: ClanHeader = ClanHeader.Loading,
    val tab: ClanTab = ClanTab.Members,
)

sealed interface ClanEvent {
    data class TabSelected(val tab: ClanTab) : ClanEvent

    /** Повторить загрузку шапки после ошибки. */
    data object Retry : ClanEvent

    /** Нажата строка участника; обрабатывается навигацией. */
    data class OpenPlayer(val playerId: String) : ClanEvent

    /** Нажата строка захваченной карты; обрабатывается навигацией. */
    data class OpenMap(val leaderboardId: String) : ClanEvent
}

@HiltViewModel
class ClanViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val clans: ClanRepository,
) : ViewModel() {
    private val tag: String = checkNotNull(savedStateHandle[ClanDestination.ARG_TAG]) {
        "ClanDestination.tag is missing"
    }

    private val _uiState = MutableStateFlow(ClanUiState(tag = tag, tab = savedTab()))
    val uiState: StateFlow<ClanUiState> = _uiState.asStateFlow()

    /**
     * Списки отдельными потоками, а не полями [ClanUiState]: `PagingData` — поток событий загрузки.
     * Потоки холодные, пока экран собирает только список открытой вкладки, вторая не грузится.
     */
    val members: Flow<PagingData<Player>> = clans.observeMembers(tag).cachedIn(viewModelScope)

    val capturedMaps: Flow<PagingData<CapturedMap>> = clans.observeCapturedMaps(tag).cachedIn(viewModelScope)

    private var headerJob: Job? = null

    init {
        loadHeader()
    }

    fun onEvent(event: ClanEvent) {
        when (event) {
            is ClanEvent.TabSelected -> {
                savedStateHandle[KEY_TAB] = event.tab.name
                _uiState.update { it.copy(tab = event.tab) }
            }
            ClanEvent.Retry -> loadHeader()
            is ClanEvent.OpenPlayer -> Unit
            is ClanEvent.OpenMap -> Unit
        }
    }

    /** Вкладка лежит в `SavedStateHandle` и переживает смерть процесса; неизвестное имя даёт [ClanTab.Members]. */
    private fun savedTab(): ClanTab =
        savedStateHandle.get<String>(KEY_TAB)?.let { name -> ClanTab.entries.firstOrNull { it.name == name } }
            ?: ClanTab.Members

    private fun loadHeader() {
        headerJob?.cancel()
        _uiState.update { it.copy(header = ClanHeader.Loading) }
        headerJob = viewModelScope.launch {
            val header = when (val result = clans.getClan(tag)) {
                is DataResult.Success -> ClanHeader.Loaded(result.data)
                is DataResult.Failure -> ClanHeader.Failed(result.error)
            }
            _uiState.update { it.copy(header = header) }
        }
    }
}
