package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Скор и его подробная статистика грузятся независимо: без статистики скор всё равно показывается.
 *
 * @property playerName ник игрока для текста «Поделиться»; `null`, пока не загружен (без него текст идёт без ника).
 */
data class ScoreDetailsUiState(
    val score: ScoreState = ScoreState.Loading,
    val stats: StatsState = StatsState.Loading,
    val playerName: String? = null,
)

sealed interface ScoreState {
    data object Loading : ScoreState

    data class Loaded(val score: Score) : ScoreState

    data class Failed(val error: DataError) : ScoreState
}

sealed interface StatsState {
    data object Loading : StatsState

    data class Loaded(val stats: ScoreStats) : StatsState

    /** Статистики нет или она не загрузилась: блок просто не показывается. */
    data object Unavailable : StatsState
}

sealed interface ScoreDetailsEvent {
    /** Повторить загрузку после ошибки. */
    data object Retry : ScoreDetailsEvent

    /** Нажата кнопка «Хайлайт» у скора [scoreId] на карте [mapHash]; обрабатывается навигацией. */
    data class OpenHighlight(val scoreId: Long, val mapHash: String) : ScoreDetailsEvent

    /** Нажата кнопка «Map Leaderboard»: лидерборд [leaderboardId]; обрабатывается навигацией. */
    data class OpenMapLeaderboard(val leaderboardId: String) : ScoreDetailsEvent

    /** Нажата кнопка «Поделиться»: [text] уходит в системное меню; обрабатывается на экране. */
    data class Share(val text: String) : ScoreDetailsEvent
}

@HiltViewModel
class ScoreDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val scoreRepository: ScoreRepository,
    private val playerRepository: PlayerRepository,
) : ViewModel() {
    private val scoreId: Long = checkNotNull(savedStateHandle[ScoreDetailsDestination.ARG_SCORE_ID]) {
        "ScoreDetailsDestination.scoreId is missing"
    }

    private val _uiState = MutableStateFlow(ScoreDetailsUiState())
    val uiState: StateFlow<ScoreDetailsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: ScoreDetailsEvent) {
        when (event) {
            ScoreDetailsEvent.Retry -> load()
            is ScoreDetailsEvent.OpenHighlight -> Unit
            is ScoreDetailsEvent.OpenMapLeaderboard -> Unit
            is ScoreDetailsEvent.Share -> Unit
        }
    }

    private fun load() {
        loadJob?.cancel()
        _uiState.value = ScoreDetailsUiState()
        loadJob = viewModelScope.launch {
            launch {
                val score = when (val result = scoreRepository.getScore(scoreId)) {
                    is DataResult.Success -> ScoreState.Loaded(result.data)
                    is DataResult.Failure -> ScoreState.Failed(result.error)
                }
                _uiState.update { it.copy(score = score) }
                if (score is ScoreState.Loaded) loadPlayerName(score.score.playerId)
            }
            launch {
                val stats = when (val result = scoreRepository.getScoreStats(scoreId)) {
                    is DataResult.Success -> StatsState.Loaded(result.data)
                    is DataResult.Failure -> StatsState.Unavailable
                }
                _uiState.update { it.copy(stats = stats) }
            }
        }
    }

    /** Ник нужен только для текста «Поделиться»: не загрузился — не страшно, текст пойдёт без него. */
    private suspend fun loadPlayerName(playerId: String) {
        // Кэш отвечает сразу, поэтому ник есть в «Поделиться» ещё до ответа сети.
        playerRepository.observePlayer(playerId).firstOrNull()?.name?.let { name ->
            _uiState.update { it.copy(playerName = name) }
        }
        playerRepository.refreshPlayer(playerId, force = false)
        val name = playerRepository.observePlayer(playerId).firstOrNull()?.name
        _uiState.update { it.copy(playerName = name ?: it.playerName) }
    }
}
