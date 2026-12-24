package io.github.nahaichukplaton.blstats.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playerRepository: PlayerRepository,
    private val myProfileRepository: MyProfileRepository,
    private val listPreferences: ListPreferencesRepository,
) : ViewModel() {
    /** Лидерборд скрывает подписки; выбор игрока для сравнения (флага нет) их показывает. */
    private val showFollowing: Boolean = savedStateHandle.get<Boolean>(ARG_SHOW_FOLLOWING) ?: true

    private val _uiState = MutableStateFlow(
        SearchUiState(
            following = if (showFollowing) FollowingSuggestions.Loading else FollowingSuggestions.Hidden,
            rankingPending = !showFollowing,
        ),
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    /** Запрос (без пробелов по краям), по которому идёт или уже выполнен поиск. */
    private var activeQuery = ""
    private var searchJob: Job? = null

    /** Закреплённый «мой профиль»: его подписки предлагаются, пока запрос пустой. */
    private var myPlayerId: String? = null
    private var followingJob: Job? = null
    private var topPlayersJob: Job? = null

    /** Страна, для которой запрошен рейтинг (`null` — мировой), и был ли он вообще запрошен. */
    private var topCountry: String? = null
    private var topRequested = false

    /** Выбор пользователя в этой сессии: перекрывает сохранённый, пока запись в хранилище не дошла до чтения. */
    private val chosenScope = MutableStateFlow<RankingScope?>(null)

    /** Счётчик повторов: каждый заново читает страну профиля, если она не загрузилась. */
    private val countryRetries = MutableStateFlow(0)
    private var countryFailed = false

    init {
        if (showFollowing) {
            viewModelScope.launch {
                myProfileRepository.myPlayerId.distinctUntilChanged().collect { playerId ->
                    myPlayerId = playerId
                    loadFollowing()
                }
            }
            loadTopPlayers(country = null)
        } else {
            observeLeaderboardScope()
        }
    }

    fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.QueryChanged -> changeQuery(event.query)
            SearchEvent.Retry -> search(activeQuery, debounce = false)
            SearchEvent.RetrySuggestions -> retryFailedSuggestions()
            is SearchEvent.RankingScopeSelected -> {
                chosenScope.value = event.scope
                viewModelScope.launch {
                    // Сбой записи глотает сам репозиторий (editOrLog): выбор уже на экране.
                    withContext(NonCancellable) {
                        listPreferences.setLeaderboardCountry(event.scope == RankingScope.Country)
                    }
                }
            }
        }
    }

    private fun changeQuery(input: String) {
        val query = limitQuery(input)
        _uiState.update { it.copy(query = query) }
        val trimmed = query.trim()
        if (trimmed != activeQuery) search(trimmed, debounce = true)
    }

    /** Отменяет предыдущий поиск: ответ на старый запрос не должен затереть результат нового. */
    private fun search(query: String, debounce: Boolean) {
        searchJob?.cancel()
        activeQuery = query
        if (query.isEmpty()) {
            setResults(SearchResults.Idle)
            // Поле очистили — подсказки снова на экране; если в прошлый раз они не загрузились, пробуем ещё раз.
            retryFailedSuggestions()
            return
        }
        searchJob = viewModelScope.launch {
            if (debounce) delay(DebounceMillis)
            setResults(SearchResults.Loading)
            val results = when (val result = playerRepository.search(query)) {
                is DataResult.Success -> {
                    if (result.data.isEmpty()) SearchResults.Empty(query) else SearchResults.Loaded(result.data)
                }
                is DataResult.Failure -> SearchResults.Failed(result.error)
            }
            setResults(results)
        }
    }

    private fun retryFailedSuggestions() {
        val state = _uiState.value
        if (state.following is FollowingSuggestions.Failed) loadFollowing()
        if (countryFailed) countryRetries.update { it + 1 }
        if (state.topPlayers is TopPlayers.Failed) loadTopPlayers(topCountry)
    }

    private fun loadTopPlayers(country: String?) {
        topPlayersJob?.cancel()
        topCountry = country
        topRequested = true
        setTopPlayers(TopPlayers.Loading)
        topPlayersJob = viewModelScope.launch {
            val topPlayers = when (val result = playerRepository.topPlayers(country)) {
                is DataResult.Success -> TopPlayers.Loaded(result.data.players)
                is DataResult.Failure -> TopPlayers.Failed(result.error)
            }
            setTopPlayers(topPlayers)
        }
    }

    /**
     * Лидерборд: рейтинг зависит от сохранённого выбора и страны закреплённого профиля. Запрос уходит один раз,
     * когда известно и то и другое, а не сначала мировой, потом страны.
     */
    private fun observeLeaderboardScope() {
        viewModelScope.launch {
            val saved = listPreferences.leaderboardCountry
                .map { it?.let { country -> if (country) RankingScope.Country else RankingScope.Global } }
            val scope = combine(saved, chosenScope) { savedScope, chosen ->
                chosen ?: savedScope ?: RankingScope.Global
            }
            val mine = myCountry(myProfileRepository, playerRepository, countryRetries)
            combine(scope, mine) { rankingScope, my -> rankingScope to my }.collect { (rankingScope, my) ->
                countryFailed = my is MyCountry.Failed
                val country = (my as? MyCountry.Known)?.code
                val wantsCountry = rankingScope == RankingScope.Country
                // Профиль ещё грузится: рейтинг страны ждёт, мировой не нужен и заголовок не показывается.
                // Не загрузился или страны нет — мировой.
                val pending = wantsCountry && my is MyCountry.Pending
                _uiState.update { it.copy(myCountry = country, rankingScope = rankingScope, rankingPending = pending) }
                if (pending) {
                    topPlayersJob?.cancel()
                    topRequested = false
                    setTopPlayers(TopPlayers.Loading)
                    return@collect
                }
                val target = if (wantsCountry) country else null
                if (!topRequested || target != topCountry) loadTopPlayers(target)
            }
        }
    }

    private fun setTopPlayers(topPlayers: TopPlayers) {
        _uiState.update { it.copy(topPlayers = topPlayers) }
    }

    /** Подписки прежнего профиля сразу убираются с экрана: они чужие для нового. */
    private fun loadFollowing() {
        followingJob?.cancel()
        val playerId = myPlayerId
        if (playerId == null) {
            setFollowing(FollowingSuggestions.NoProfile)
            return
        }
        setFollowing(FollowingSuggestions.Loading)
        followingJob = viewModelScope.launch {
            val following = when (val result = playerRepository.following(playerId)) {
                is DataResult.Success -> FollowingSuggestions.Loaded(result.data)
                is DataResult.Failure -> FollowingSuggestions.Failed(result.error)
            }
            setFollowing(following)
        }
    }

    private fun setFollowing(following: FollowingSuggestions) {
        _uiState.update { it.copy(following = following) }
    }

    private fun setResults(results: SearchResults) {
        _uiState.update { it.copy(results = results) }
    }

    companion object {
        /** Пауза после последнего изменения запроса, чтобы не слать запрос на каждую букву. */
        const val DebounceMillis = 400L

        /** Самый длинный запрос в символах; лишнее при вводе и вставке отбрасывается. */
        const val MaxQueryLength = 100

        /** Ключ аргумента навигации: показывать ли подписки (нет в `SavedStateHandle` — показывать). */
        const val ARG_SHOW_FOLLOWING = "showFollowing"
    }
}

/** Вставленный длинный текст не уходит в запрос целиком; пара суррогатов (эмодзи) на границе не рвётся. */
private fun limitQuery(query: String): String {
    val max = SearchViewModel.MaxQueryLength
    if (query.length <= max) return query
    return query.substring(0, if (query[max - 1].isHighSurrogate()) max - 1 else max)
}
