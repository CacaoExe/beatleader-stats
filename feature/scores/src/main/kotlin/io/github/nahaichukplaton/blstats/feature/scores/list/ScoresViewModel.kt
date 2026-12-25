package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/** Пауза после последнего ввода, после которой запрос уходит на сервер. */
internal val SearchDebounce = 400.milliseconds

/**
 * @property sort выбранная сортировка.
 * @property sortPending сохранённая сортировка ещё не прочитана: [sort] пока не настоящая, её подпись не показывается.
 * @property query текст в поле поиска как его ввёл пользователь, до обрезки и задержки.
 */
data class ScoresUiState(
    val sort: ScoreSort = ScoreSort.Recent,
    val query: String = "",
    val sortPending: Boolean = false,
)

sealed interface ScoresEvent {
    data class SortSelected(val sort: ScoreSort) : ScoresEvent
    data class QueryChanged(val query: String) : ScoresEvent
}

@HiltViewModel
class ScoresViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val scoreRepository: ScoreRepository,
    private val listPreferences: ListPreferencesRepository,
) : ViewModel() {
    private val playerId: String = checkNotNull(savedStateHandle[ARG_PLAYER_ID]) {
        "playerId is missing"
    }

    private val _uiState = MutableStateFlow(ScoresUiState(sortPending = true))
    val uiState: StateFlow<ScoresUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val name = listPreferences.sortName(SortScope.Scores).first()
            val saved = ScoreSort.entries.firstOrNull { it.name == name } ?: ScoreSort.Recent
            // Выбор пользователя, сделанный до чтения, важнее сохранённого.
            _uiState.update { if (it.sortPending) it.copy(sort = saved, sortPending = false) else it }
        }
    }

    /**
     * Постраничный список скоров для выбранной сортировки и поискового запроса.
     *
     * Идёт отдельным потоком, а не полем [ScoresUiState]: `PagingData` — это поток событий
     * загрузки, его нельзя хранить как обычное значение состояния.
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val scores: Flow<PagingData<Score>> = combine(
        _uiState
            .map { it.query.trim().ifEmpty { null } }
            .distinctUntilChanged()
            .debounce { if (it == null) 0 else SearchDebounce.inWholeMilliseconds },
        // Ждём сохранённую сортировку, чтобы не грузить список дважды.
        _uiState.filter { !it.sortPending }.map { it.sort }.distinctUntilChanged(),
    ) { search, sort -> sort to search }
        .distinctUntilChanged()
        .flatMapLatest { (sort, search) -> scoreRepository.observeScores(playerId, sort, search) }
        .cachedIn(viewModelScope)

    fun onEvent(event: ScoresEvent) {
        when (event) {
            is ScoresEvent.SortSelected -> {
                _uiState.update { it.copy(sort = event.sort, sortPending = false) }
                // Запись доводим до конца, даже если экран закрыли сразу после выбора.
                viewModelScope.launch {
                    withContext(NonCancellable) { listPreferences.setSortName(SortScope.Scores, event.sort.name) }
                }
            }
            is ScoresEvent.QueryChanged -> _uiState.update { it.copy(query = event.query) }
        }
    }

    companion object {
        /** Имя аргумента в `SavedStateHandle`; совпадает с именем аргумента `ProfileDestination`. */
        const val ARG_PLAYER_ID = "playerId"
    }
}
