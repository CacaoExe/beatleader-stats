package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.data.repository.mapListSort
import io.github.nahaichukplaton.blstats.core.data.repository.setMapListSort
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.mapListSectionOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * @property sort выбранная сортировка; `null`, пока не прочитана сохранённая.
 * @property query текст в поле поиска как его ввёл пользователь, до обрезки и задержки.
 * @property stars положение ползунка; список меняется, только когда его отпустили.
 * @property starsExpanded раскрыта карточка с ползунком.
 */
data class MapListUiState(
    val section: MapListSection,
    val sort: MapListSort? = null,
    val query: String = "",
    val stars: StarsRange = StarsRange.All,
    val starsExpanded: Boolean = false,
) {
    /** Звёзды других разделов сервер фильтрует по значениям, которых не показывает: результат выглядел бы случайным. */
    val hasStars: Boolean get() = section == MapListSection.Ranked

    val sortOptions: List<MapListSort>
        get() = if (hasStars) MapListSort.entries else MapListSort.entries - MapListSort.Stars
}

/** Ключи `SavedStateHandle`: поиск и применённые звёзды переживают смерть процесса. */
private const val KEY_QUERY = "query"
private const val KEY_STARS_FROM = "starsFrom"
private const val KEY_STARS_TO = "starsTo"

/** С какими сортировкой, поиском и звёздами загружен список. */
data class MapListQuery(val sort: MapListSort, val search: String = "", val stars: StarsRange = StarsRange.All)

/** Список для одного [query]. На каждый новый запрос поток [maps] новый: строки прошлого запроса не остаются. */
class MapList(val query: MapListQuery, val maps: Flow<PagingData<BeatMap>>)

sealed interface MapListEvent {
    /** Нажата строка карты; обрабатывается навигацией. */
    data class OpenMap(val map: BeatMap) : MapListEvent
    data class SortSelected(val sort: MapListSort) : MapListEvent
    data class QueryChanged(val query: String) : MapListEvent

    /** «Search» на клавиатуре: ищем сразу, без задержки. */
    data object SearchSubmitted : MapListEvent

    /** Нажата кнопка фильтра: карточка с ползунком раскрывается или сворачивается. */
    data object StarsToggled : MapListEvent

    /** Ползунок двигают; список ещё прежний. */
    data class StarsChanged(val from: Int, val to: Int) : MapListEvent

    /** Ползунок отпустили. */
    data object StarsApplied : MapListEvent
    data object StarsReset : MapListEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MapListViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val catalog: MapCatalogRepository,
    private val listPreferences: ListPreferencesRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        MapListUiState(
            section = mapListSectionOf(savedStateHandle[MapListDestination.ARG_SECTION]),
            query = savedStateHandle[KEY_QUERY] ?: "",
            stars = StarsRange(
                from = savedStateHandle[KEY_STARS_FROM] ?: StarsRange.All.from,
                to = savedStateHandle[KEY_STARS_TO] ?: StarsRange.All.to,
            ),
        ),
    )
    val uiState: StateFlow<MapListUiState> = _uiState.asStateFlow()

    /** Поиск, по которому загружен список: без пробелов по краям и после задержки. */
    private val appliedSearch = MutableStateFlow(_uiState.value.query.trim())

    /** Последний запрошенный поиск; может ещё ждать задержки в [searchJob]. */
    private var requestedSearch = appliedSearch.value
    private var searchJob: Job? = null

    /** Звёзды, по которым загружен список. */
    private val appliedStars = MutableStateFlow(_uiState.value.stars)

    /** Список для текущего запроса; `null`, пока не прочитана сохранённая сортировка. */
    val list: StateFlow<MapList?> = combine(
        _uiState.mapNotNull { it.sort }.distinctUntilChanged(),
        appliedSearch,
        appliedStars,
        ::MapListQuery,
    )
        .transformLatest { query ->
            // Кэш страниц живёт, пока запрос текущий, а не до закрытия экрана.
            coroutineScope {
                val maps = catalog.observeMaps(_uiState.value.section, query.sort, query.filter())
                emit(MapList(query, maps.cachedIn(this)))
                awaitCancellation()
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val saved = listPreferences.mapListSort().first()
            // Сохранённая сортировка одна на все разделы: там, где её нет, список новый, а сохранённая остаётся.
            _uiState.update { state ->
                if (state.sort != null) return@update state
                state.copy(sort = saved.takeIf { it in state.sortOptions } ?: MapListSort.Newest)
            }
        }
    }

    fun onEvent(event: MapListEvent) {
        when (event) {
            is MapListEvent.OpenMap -> Unit
            is MapListEvent.SortSelected -> {
                _uiState.update { it.copy(sort = event.sort) }
                // Запись доводим до конца, даже если экран закрыли сразу после выбора.
                viewModelScope.launch {
                    withContext(NonCancellable) { listPreferences.setMapListSort(event.sort) }
                }
            }
            is MapListEvent.QueryChanged -> changeQuery(event.query)
            MapListEvent.SearchSubmitted -> search(_uiState.value.query.trim(), debounce = false)
            MapListEvent.StarsToggled -> _uiState.update { it.copy(starsExpanded = !it.starsExpanded) }
            is MapListEvent.StarsChanged ->
                _uiState.update { it.copy(stars = it.stars.movedTo(event.from, event.to)) }
            MapListEvent.StarsApplied -> applyStars()
            MapListEvent.StarsReset -> {
                _uiState.update { it.copy(stars = StarsRange.All) }
                applyStars()
            }
        }
    }

    private fun applyStars() {
        val state = _uiState.value
        if (!state.hasStars) return
        savedStateHandle[KEY_STARS_FROM] = state.stars.from
        savedStateHandle[KEY_STARS_TO] = state.stars.to
        appliedStars.value = state.stars
    }

    private fun changeQuery(input: String) {
        val query = limitQuery(input)
        savedStateHandle[KEY_QUERY] = query
        _uiState.update { it.copy(query = query) }
        val trimmed = query.trim()
        // Очищенное поле возвращает весь список сразу.
        if (trimmed != requestedSearch) search(trimmed, debounce = trimmed.isNotEmpty())
    }

    private fun search(query: String, debounce: Boolean) {
        searchJob?.cancel()
        requestedSearch = query
        if (!debounce) {
            appliedSearch.value = query
            return
        }
        searchJob = viewModelScope.launch {
            delay(DebounceMillis)
            appliedSearch.value = query
        }
    }

    companion object {
        /** Пауза после последнего изменения запроса, как в поиске игроков и кланов. */
        const val DebounceMillis = 400L

        /** Самый длинный запрос в символах, как в поиске игроков и кланов. */
        const val MaxQueryLength = 100
    }
}

private fun MapListQuery.filter() =
    MapListFilter(search = search, starsFrom = stars.lowerBound, starsTo = stars.upperBound)

/** Лишнее при вводе и вставке отбрасывается; пара суррогатов (эмодзи) на границе не рвётся. */
private fun limitQuery(query: String): String {
    val max = MapListViewModel.MaxQueryLength
    if (query.length <= max) return query
    return query.substring(0, if (query[max - 1].isHighSurrogate()) max - 1 else max)
}
