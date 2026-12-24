package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.clanSort
import io.github.nahaichukplaton.blstats.core.data.repository.setClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.holdRetry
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** Ключ выбранной вкладки в `SavedStateHandle`. */
private const val KEY_TAB = "tab"

/** Вкладки рейтинга: все кланы или кланы закреплённого профиля. */
enum class ClanRankingTab { All, Mine }

/**
 * @property sort выбранная сортировка; `null`, пока не прочитана сохранённая.
 * @property query текст в поле поиска как его ввёл пользователь, до обрезки и задержки.
 * @property myClans кланы закреплённого профиля в его порядке; `null`, пока они грузятся или профиля нет.
 * Пустой список — кланов у профиля нет или они не загрузились, различить это нельзя.
 * @property needsProfile профиль не закреплён; `false`, пока это не прочитано.
 */
data class ClanRankingUiState(
    val sort: ClanSort? = null,
    val query: String = "",
    val tab: ClanRankingTab = ClanRankingTab.All,
    val myClans: List<ClanSummary>? = null,
    val needsProfile: Boolean = false,
)

/** С какой сортировкой и каким поиском загружен список. Пустой [search] — весь рейтинг. */
data class ClanRankingQuery(val sort: ClanSort, val search: String = "")

/**
 * Рейтинг для одного [query]. На каждый новый запрос поток [clans] новый: строки прошлой сортировки не остаются
 * на экране под новой, и ошибка загрузки не прячется за ними.
 */
class ClanRanking(val query: ClanRankingQuery, val clans: Flow<PagingData<ClanSummary>>)

sealed interface ClanRankingEvent {
    /** Нажата строка клана; обрабатывается навигацией. */
    data class OpenClan(val tag: String) : ClanRankingEvent

    /** Нажата «Find a player» на «My clans» без закреплённого профиля; обрабатывается навигацией. */
    data object FindPlayer : ClanRankingEvent
    data class TabSelected(val tab: ClanRankingTab) : ClanRankingEvent
    data class SortSelected(val sort: ClanSort) : ClanRankingEvent
    data class QueryChanged(val query: String) : ClanRankingEvent

    /** «Search» на клавиатуре: ищем сразу, без задержки. */
    data object SearchSubmitted : ClanRankingEvent

    /**
     * Повтор с любой вкладки; сам список рейтинга повторяет `LazyPagingItems.retry`. «My clans» загружаются заново,
     * только если их список пуст: показанные кланы новый сбой сети не убирает, но и пропущенный среди них клан не
     * догружается.
     */
    data object Retry : ClanRankingEvent
}

/** Поля «My clans» из [ClanRankingUiState]: меняются вместе. */
private data class MyClans(val clans: List<ClanSummary>? = null, val needsProfile: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ClanRankingViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val clanRepository: ClanRepository,
    private val myProfile: MyProfileRepository,
    private val listPreferences: ListPreferencesRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ClanRankingUiState(tab = savedTab()))
    val uiState: StateFlow<ClanRankingUiState> = _uiState.asStateFlow()

    /** Поиск, по которому загружен список: без пробелов по краям и после задержки. */
    private val appliedSearch = MutableStateFlow("")

    /** Последний запрошенный поиск; может ещё ждать задержки в [searchJob]. */
    private var requestedSearch = ""
    private var searchJob: Job? = null

    /** Счётчик повторов: каждый загружает «My clans» заново, сам репозиторий после сбоя этого не делает. */
    private val myClansRetries = MutableStateFlow(0)

    /** Рейтинг для текущих сортировки и поиска; `null`, пока не прочитана сохранённая сортировка. */
    val ranking: StateFlow<ClanRanking?> = combine(
        _uiState.mapNotNull { it.sort }.distinctUntilChanged(),
        appliedSearch,
        ::ClanRankingQuery,
    )
        .transformLatest { query ->
            // Кэш страниц живёт, пока запрос текущий, а не до закрытия экрана.
            coroutineScope {
                emit(ClanRanking(query, clanRepository.observeClans(query.sort, query.search).cachedIn(this)))
                awaitCancellation()
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val saved = listPreferences.clanSort().first()
            _uiState.update { if (it.sort == null) it.copy(sort = saved) else it }
        }
        // Отдельно от рейтинга: этот поток молчит, пока не ответит сеть.
        viewModelScope.launch {
            myClansRetries
                .flatMapLatest { retries -> loadMyClans(isRetry = retries > 0) }
                .collect { mine -> _uiState.update { it.copy(myClans = mine.clans, needsProfile = mine.needsProfile) } }
        }
    }

    fun onEvent(event: ClanRankingEvent) {
        when (event) {
            is ClanRankingEvent.OpenClan, ClanRankingEvent.FindPlayer -> Unit
            is ClanRankingEvent.TabSelected -> selectTab(event.tab)
            is ClanRankingEvent.SortSelected -> {
                _uiState.update { it.copy(sort = event.sort) }
                // Запись доводим до конца, даже если экран закрыли сразу после выбора.
                viewModelScope.launch {
                    withContext(NonCancellable) { listPreferences.setClanSort(event.sort) }
                }
            }
            is ClanRankingEvent.QueryChanged -> changeQuery(event.query)
            ClanRankingEvent.SearchSubmitted -> search(_uiState.value.query.trim(), debounce = false)
            ClanRankingEvent.Retry -> if (_uiState.value.myClans?.isEmpty() == true) myClansRetries.update { it + 1 }
        }
    }

    /**
     * За профилем следим здесь, а не только в репозитории: тот отдаёт пустой список и без профиля, и сразу после его
     * смены, пока новые кланы ещё грузятся.
     */
    private fun loadMyClans(isRetry: Boolean): Flow<MyClans> {
        val pause = flow { emit(holdRetry(isRetry) {}) }
        return myProfile.myPlayerId
            .distinctUntilChanged()
            .flatMapLatest { playerId ->
                if (playerId == null) {
                    flowOf(MyClans(needsProfile = true))
                } else {
                    clanRepository.observeMyClans().map { MyClans(it) }.onStart { emit(MyClans()) }
                }
            }
            .catch { error ->
                if (error !is IOException) throw error
                // Профиль не прочитался: как и при сбое сети, остаётся повтор.
                emit(MyClans(clans = emptyList()))
            }
            .combine(pause) { mine, _ -> mine }
            .onStart { emit(MyClans()) }
    }

    /** Вкладка лежит в `SavedStateHandle` и переживает смерть процесса; неизвестное имя даёт [ClanRankingTab.All]. */
    private fun savedTab(): ClanRankingTab =
        savedStateHandle.get<String>(KEY_TAB)?.let { name -> ClanRankingTab.entries.firstOrNull { it.name == name } }
            ?: ClanRankingTab.All

    private fun selectTab(tab: ClanRankingTab) {
        // Поиск идёт только по всем кланам, поэтому на «My clans» его нет.
        if (tab == ClanRankingTab.Mine) changeQuery("")
        savedStateHandle[KEY_TAB] = tab.name
        _uiState.update { it.copy(tab = tab) }
    }

    private fun changeQuery(input: String) {
        val query = limitQuery(input)
        if (query.isNotBlank() && _uiState.value.tab == ClanRankingTab.Mine) selectTab(ClanRankingTab.All)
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
        /** Пауза после последнего изменения запроса, как в поиске игроков. */
        const val DebounceMillis = 400L

        /** Самый длинный запрос в символах, как в поиске игроков. */
        const val MaxQueryLength = 100
    }
}

/** Лишнее при вводе и вставке отбрасывается; пара суррогатов (эмодзи) на границе не рвётся. */
private fun limitQuery(query: String): String {
    val max = ClanRankingViewModel.MaxQueryLength
    if (query.length <= max) return query
    return query.substring(0, if (query[max - 1].isHighSurrogate()) max - 1 else max)
}
