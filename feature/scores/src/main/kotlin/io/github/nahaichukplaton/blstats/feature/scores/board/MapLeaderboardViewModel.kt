package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MapLeaderboardRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.feature.scores.navigation.MapLeaderboardDestination
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Чьи результаты показывает список: все игроки или игроки страны «моего профиля». */
enum class LeaderboardScope { Global, Country }

/** Шапка лидерборда: сведения о карте и число результатов. */
sealed interface LeaderboardHeader {
    data object Loading : LeaderboardHeader

    /**
     * @property country страна, по которой посчитан `leaderboard.totalPlays`; `null` — по всем игрокам.
     */
    data class Loaded(val leaderboard: MapLeaderboard, val country: String? = null) : LeaderboardHeader {
        /**
         * Число результатов, если оно посчитано для [activeCountry].
         * `null` - число относится к другому списку.
         */
        fun playsFor(activeCountry: String?): Int? = leaderboard.totalPlays.takeIf { country == activeCountry }
    }

    data class Failed(val error: DataError) : LeaderboardHeader
}

/**
 * @property myPlayerId ID «моего профиля»; `null`, если он не закреплён (своих строк в списке нет).
 * @property country код страны «моего профиля» для переключателя; `null`, если профиль не закреплён,
 * не загружен или страна у него не указана.
 * @property yourPlace мой скор на этой карте; `null`, если его нет или он ещё не загрузился.
 */
data class MapLeaderboardUiState(
    val header: LeaderboardHeader = LeaderboardHeader.Loading,
    val scope: LeaderboardScope = LeaderboardScope.Global,
    val myPlayerId: String? = null,
    val country: String? = null,
    val yourPlace: Score? = null,
) {
    /** Переключатель Global / Country показываем только там, где известна страна «моего профиля». */
    val showsScopeSwitch: Boolean get() = country != null

    /** Страна, по которой отфильтрован список; `null` для мирового. */
    val activeCountry: String? get() = country.takeIf { scope == LeaderboardScope.Country }
}

sealed interface MapLeaderboardEvent {
    data class ScopeSelected(val scope: LeaderboardScope) : MapLeaderboardEvent

    /** Повторить загрузку шапки после ошибки. */
    data object Retry : MapLeaderboardEvent

    /** Нажат аватар игрока; обрабатывается навигацией. */
    data class OpenPlayer(val playerId: String) : MapLeaderboardEvent

    /** Нажата строка результата или «Your place»; обрабатывается навигацией. */
    data class OpenScore(val scoreId: Long) : MapLeaderboardEvent
}

@HiltViewModel
class MapLeaderboardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val leaderboards: MapLeaderboardRepository,
    private val scores: ScoreRepository,
    private val players: PlayerRepository,
    private val myProfile: MyProfileRepository,
) : ViewModel() {
    private val leaderboardId: String = checkNotNull(savedStateHandle[MapLeaderboardDestination.ARG_LEADERBOARD_ID]) {
        "MapLeaderboardDestination.leaderboardId is missing"
    }

    private val _uiState = MutableStateFlow(MapLeaderboardUiState())
    val uiState: StateFlow<MapLeaderboardUiState> = _uiState.asStateFlow()

    private val headerRetries = MutableStateFlow(0)

    /**
     * Результаты постранично. Отдельным потоком, а не полем [MapLeaderboardUiState]: `PagingData` — поток событий
     * загрузки. Список перезапрашивается при смене страны.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val entries: Flow<PagingData<LeaderboardEntry>> = _uiState
        .map { it.activeCountry }
        .distinctUntilChanged()
        .flatMapLatest { country -> leaderboards.observeEntries(leaderboardId, country) }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            // Шапка следует за списком: страна меняется и по выбору, и вместе с профилем.
            combine(_uiState.map { it.activeCountry }.distinctUntilChanged(), headerRetries) { country, _ -> country }
                .collectLatest { country -> loadHeader(country) }
        }
        viewModelScope.launch {
            myProfile.myPlayerId.distinctUntilChanged().collectLatest { playerId -> followMyProfile(playerId) }
        }
    }

    fun onEvent(event: MapLeaderboardEvent) {
        when (event) {
            is MapLeaderboardEvent.ScopeSelected -> selectScope(event.scope)
            MapLeaderboardEvent.Retry -> retryHeader()
            is MapLeaderboardEvent.OpenPlayer -> Unit
            is MapLeaderboardEvent.OpenScore -> Unit
        }
    }

    private fun selectScope(scope: LeaderboardScope) {
        val state = _uiState.value
        if (scope == state.scope || (scope == LeaderboardScope.Country && state.country == null)) return
        _uiState.update { it.copy(scope = scope) }
    }

    private fun retryHeader() {
        _uiState.update { it.copy(header = LeaderboardHeader.Loading) }
        headerRetries.update { it + 1 }
    }

    /** Число результатов считается по выбранной стране; старая шапка остаётся на экране, пока приходит новая. */
    private suspend fun loadHeader(country: String?) {
        when (val result = leaderboards.getLeaderboard(leaderboardId, country)) {
            is DataResult.Success ->
                _uiState.update { it.copy(header = LeaderboardHeader.Loaded(result.data, country)) }
            is DataResult.Failure -> _uiState.update {
                // Ошибка пересчёта по стране не стирает показанную карту; число результатов при этом скрывается.
                val failed = it.copy(header = LeaderboardHeader.Failed(result.error))
                if (it.header is LeaderboardHeader.Loaded) it else failed
            }
        }
    }

    /** Следит за закреплённым профилем: его страна для переключателя и его скор на этой карте. */
    private suspend fun followMyProfile(playerId: String?) = coroutineScope {
        _uiState.update {
            it.copy(
                myPlayerId = playerId,
                country = null,
                yourPlace = null,
                scope = LeaderboardScope.Global.takeIf { playerId == null } ?: it.scope,
            )
        }
        if (playerId == null) return@coroutineScope
        launch { players.refreshPlayer(playerId, force = false) }
        launch { loadYourPlace(playerId) }
        players.observePlayer(playerId).collect { player ->
            val country = player?.country?.trim()?.takeIf { countryFlagEmoji(it).isNotEmpty() }
            _uiState.update {
                it.copy(country = country, scope = if (country == null) LeaderboardScope.Global else it.scope)
            }
        }
    }

    /** Ключ карты известен только из шапки, поэтому ждём её. Нет скора или ошибка — строки «Your place» нет. */
    private suspend fun loadYourPlace(playerId: String) {
        val leaderboard = _uiState.mapNotNull { (it.header as? LeaderboardHeader.Loaded)?.leaderboard }.first()
        val key = LeaderboardKey(leaderboard.map.hash, leaderboard.difficulty.difficulty, leaderboard.difficulty.mode)
        val score = (scores.getScoreOnMap(playerId, key, force = false) as? DataResult.Success)?.data
        _uiState.update { if (it.myPlayerId == playerId) it.copy(yourPlace = score) else it }
    }
}
