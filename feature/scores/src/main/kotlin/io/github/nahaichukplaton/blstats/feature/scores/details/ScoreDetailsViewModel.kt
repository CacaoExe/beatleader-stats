package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Скор и его подробная статистика грузятся независимо, игрок — после скора: его ID известен только оттуда. Без
 * статистики и без игрока скор всё равно показывается.
 *
 * @property player чей это скор: строка под шапкой карты и ник в тексте «Поделиться» (не загружен — текст без ника).
 */
data class ScoreDetailsUiState(
    val score: ScoreState = ScoreState.Loading,
    val stats: StatsState = StatsState.Loading,
    val player: PlayerState = PlayerState.Loading,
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

sealed interface PlayerState {
    data object Loading : PlayerState

    data class Loaded(val player: Player) : PlayerState

    /** Игрок не загрузился, и в кэше его нет: строка показывается без ника, но профиль открывает. */
    data object Unavailable : PlayerState
}

sealed interface ScoreDetailsEvent {
    /** Повторить загрузку после ошибки. */
    data object Retry : ScoreDetailsEvent

    /** Нажата кнопка «Хайлайт» у скора [scoreId] на карте [mapHash]; обрабатывается навигацией. */
    data class OpenHighlight(val scoreId: Long, val mapHash: String) : ScoreDetailsEvent

    /** Нажата кнопка «Map Leaderboard»: лидерборд [leaderboardId]; обрабатывается навигацией. */
    data class OpenMapLeaderboard(val leaderboardId: String) : ScoreDetailsEvent

    /** Нажата строка игрока [playerId]; обрабатывается навигацией. */
    data class OpenPlayer(val playerId: String) : ScoreDetailsEvent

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
            is ScoreDetailsEvent.OpenPlayer -> Unit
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
                if (score is ScoreState.Loaded) followPlayer(score.score.playerId)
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

    /**
     * Следит за игроком в базе, пока жив экран: сначала приходит кэш, потом ответ сети, а после ошибки — и профиль,
     * загруженный другим экраном. Уже показанный игрок не пропадает. Не загрузился — не страшно: скор виден и без него.
     */
    private suspend fun followPlayer(playerId: String) = coroutineScope {
        launch {
            playerRepository.observePlayer(playerId).filterNotNull().collect { player ->
                _uiState.update { it.copy(player = PlayerState.Loaded(player)) }
            }
        }
        playerRepository.refreshPlayer(playerId, force = false)
        // Спрашиваем базу, а не состояние: ошибка сети может прийти раньше кэша, и строка мигнула бы без ника.
        val isMissing = playerRepository.observePlayer(playerId).firstOrNull() == null
        _uiState.update {
            if (isMissing && it.player is PlayerState.Loading) it.copy(player = PlayerState.Unavailable) else it
        }
    }
}
