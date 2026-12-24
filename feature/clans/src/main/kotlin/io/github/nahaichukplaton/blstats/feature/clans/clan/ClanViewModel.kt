package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.getOrNull
import io.github.nahaichukplaton.blstats.feature.clans.holdRetry
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Ключ выбранной вкладки в `SavedStateHandle`. */
private const val KEY_TAB = "tab"

/** Вкладки экрана клана. */
enum class ClanTab { Members, Maps }

/** Что показывает график истории: число захваченных карт или PP. */
enum class ClanHistoryMode { Captured, Pp }

/** Шапка клана. */
sealed interface ClanHeader {
    data object Loading : ClanHeader

    data class Loaded(val details: ClanDetails) : ClanHeader

    data class Failed(val error: DataError) : ClanHeader
}

/**
 * @property history точки истории от старых к новым; `null`, пока они грузятся. Пустой список — показывать нечего:
 * истории нет или она не загрузилась.
 * @property historyExpanded раскрыта ли карточка истории; выбор один на все кланы и переживает перезапуск. Открытая
 * страница, на которой карточку уже нажимали, держит свой выбор: сделанный потом на другой странице её не меняет.
 */
data class ClanUiState(
    val tag: String,
    val header: ClanHeader = ClanHeader.Loading,
    val tab: ClanTab = ClanTab.Members,
    val history: List<ClanHistoryPoint>? = null,
    val historyMode: ClanHistoryMode = ClanHistoryMode.Captured,
    val historyExpanded: Boolean = false,
    val memberSort: ClanMemberSort = ClanMemberSort.Pp,
    val mapSort: ClanMapSort = ClanMapSort.CapturedFirst,
)

sealed interface ClanEvent {
    data class TabSelected(val tab: ClanTab) : ClanEvent

    data class HistoryModeSelected(val mode: ClanHistoryMode) : ClanEvent

    data class HistoryExpandedChanged(val expanded: Boolean) : ClanEvent

    data class MemberSortSelected(val sort: ClanMemberSort) : ClanEvent

    data class MapSortSelected(val sort: ClanMapSort) : ClanEvent

    /** Повторить загрузку шапки после ошибки. */
    data object Retry : ClanEvent

    /** Нажата строка участника; обрабатывается навигацией. */
    data class OpenPlayer(val playerId: String) : ClanEvent

    /** Нажата строка карты; обрабатывается навигацией. */
    data class OpenMap(val leaderboardId: String) : ClanEvent

    /** Нажата ссылка в описании; адрес `http` или `https` открывает Route. */
    data class OpenLink(val url: String) : ClanEvent
}

@HiltViewModel
class ClanViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val clans: ClanRepository,
    private val listPreferences: ListPreferencesRepository,
) : ViewModel() {
    private val tag: String = checkNotNull(savedStateHandle[ClanDestination.ARG_TAG]) {
        "ClanDestination.tag is missing"
    }

    private val _uiState = MutableStateFlow(ClanUiState(tag = tag, tab = savedTab()))
    val uiState: StateFlow<ClanUiState> = _uiState.asStateFlow()

    /**
     * Списки отдельными потоками, а не полями [ClanUiState]: `PagingData` — поток событий загрузки. У каждой
     * сортировки свой поток: старые строки не остаются под новой подписью, а возврат к прошлой сортировке не
     * загружает её заново. Потоки холодные и создаются по запросу, поэтому неоткрытая вкладка в сеть не ходит.
     */
    private val memberLists = mutableMapOf<ClanMemberSort, Flow<PagingData<Player>>>()
    private val mapLists = mutableMapOf<ClanMapSort, Flow<PagingData<ClanMap>>>()

    private var headerJob: Job? = null

    /** Карточку истории уже нажимали на этой странице: сохранённое значение её больше не меняет. */
    private var isHistoryChosen = false

    init {
        loadHeader()
        viewModelScope.launch {
            // Не только первое значение: страница под другой страницей клана подхватывает выбор, сделанный там.
            listPreferences.clanHistoryExpanded.collect { saved ->
                if (!isHistoryChosen) _uiState.update { it.copy(historyExpanded = saved ?: false) }
            }
        }
    }

    /** Участники в порядке [sort]; на один порядок всегда один и тот же поток. */
    fun members(sort: ClanMemberSort): Flow<PagingData<Player>> =
        memberLists.getOrPut(sort) { clans.observeMembers(tag, sort).cachedIn(viewModelScope) }

    /** Карты в порядке [sort]; на один порядок всегда один и тот же поток. */
    fun maps(sort: ClanMapSort): Flow<PagingData<ClanMap>> =
        mapLists.getOrPut(sort) { clans.observeMaps(tag, sort).cachedIn(viewModelScope) }

    fun onEvent(event: ClanEvent) {
        when (event) {
            is ClanEvent.TabSelected -> {
                savedStateHandle[KEY_TAB] = event.tab.name
                _uiState.update { it.copy(tab = event.tab) }
            }
            is ClanEvent.HistoryModeSelected -> _uiState.update { it.copy(historyMode = event.mode) }
            is ClanEvent.HistoryExpandedChanged -> changeHistoryExpanded(event.expanded)
            is ClanEvent.MemberSortSelected -> _uiState.update { it.copy(memberSort = event.sort) }
            is ClanEvent.MapSortSelected -> _uiState.update { it.copy(mapSort = event.sort) }
            ClanEvent.Retry -> loadHeader(isRetry = true)
            is ClanEvent.OpenPlayer, is ClanEvent.OpenMap, is ClanEvent.OpenLink -> Unit
        }
    }

    private fun changeHistoryExpanded(expanded: Boolean) {
        isHistoryChosen = true
        _uiState.update { it.copy(historyExpanded = expanded) }
        viewModelScope.launch {
            // Запись доводим до конца, даже если экран закрыли сразу. Сбой записи глотает сам репозиторий.
            withContext(NonCancellable) { listPreferences.setClanHistoryExpanded(expanded) }
        }
    }

    /** Вкладка лежит в `SavedStateHandle` и переживает смерть процесса; неизвестное имя даёт [ClanTab.Members]. */
    private fun savedTab(): ClanTab =
        savedStateHandle.get<String>(KEY_TAB)?.let { name -> ClanTab.entries.firstOrNull { it.name == name } }
            ?: ClanTab.Members

    private fun loadHeader(isRetry: Boolean = false) {
        headerJob?.cancel()
        _uiState.update { it.copy(header = ClanHeader.Loading, history = null) }
        headerJob = viewModelScope.launch {
            val header = when (val result = holdRetry(isRetry) { clans.getClan(tag) }) {
                is DataResult.Success -> ClanHeader.Loaded(result.data)
                is DataResult.Failure -> ClanHeader.Failed(result.error)
            }
            _uiState.update { it.copy(header = header) }
            if (header is ClanHeader.Loaded) loadHistory(header.details.summary.id)
        }
    }

    /** История запрашивается по числовому ID, поэтому только после шапки. Без неё экран работает: нет лишь графика. */
    private suspend fun loadHistory(clanId: Int) {
        val history = clans.getHistory(clanId).getOrNull().orEmpty()
        val mode = if (history.any { it.capturedMapsCount > 0 }) ClanHistoryMode.Captured else ClanHistoryMode.Pp
        _uiState.update { it.copy(history = history, historyMode = mode) }
    }
}
