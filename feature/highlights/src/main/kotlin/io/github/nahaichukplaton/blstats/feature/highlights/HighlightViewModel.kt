package io.github.nahaichukplaton.blstats.feature.highlights

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.PreviewRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.HighlightDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val REPLAY_VIEWER_URL = "https://replay.beatleader.com/"

/** Переводит реплей в фазу [to], только если он сейчас в фазе [from]: запоздавшие уведомления не мешают. */
private fun ReplayState.Open.advance(from: ReplayPhase, to: ReplayPhase): ReplayState.Open =
    if (phase == from) copy(phase = to) else this

/**
 * Хайлайт скора: реплей на фрагменте превью карты.
 *
 * Просмотрщик открывается сам, как только найдена точка превью: экран открывают одним нажатием
 * именно ради реплея.
 */
@HiltViewModel
class HighlightViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val previewRepository: PreviewRepository,
) : ViewModel() {
    private val scoreId: Long = checkNotNull(savedStateHandle[HighlightDestination.ARG_SCORE_ID]) {
        "HighlightDestination.scoreId is missing"
    }
    private val mapHash: String = checkNotNull(savedStateHandle[HighlightDestination.ARG_MAP_HASH]) {
        "HighlightDestination.mapHash is missing"
    }

    private val _uiState = MutableStateFlow(HighlightUiState())
    val uiState: StateFlow<HighlightUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: HighlightEvent) {
        when (event) {
            HighlightEvent.Retry -> load()
            HighlightEvent.ReplayStarted ->
                updateOpenReplay { it.advance(from = ReplayPhase.Loading, to = ReplayPhase.Playing) }
            HighlightEvent.ReplayWindowEnded ->
                updateOpenReplay { it.advance(from = ReplayPhase.Playing, to = ReplayPhase.WindowEnded) }
            // Новая страница открыта на паузе в начале фрагмента: фрагмент играем заново, а «целиком» оставляем.
            HighlightEvent.PageReloaded -> updateOpenReplay {
                if (it.phase == ReplayPhase.Full) it else it.copy(phase = ReplayPhase.Loading)
            }
            HighlightEvent.RepeatReplay ->
                updateOpenReplay { it.copy(session = it.session + 1, phase = ReplayPhase.Loading) }
            HighlightEvent.WatchFullReplay -> updateOpenReplay { it.copy(phase = ReplayPhase.Full) }
        }
    }

    private fun load() {
        loadJob?.cancel()
        _uiState.value = HighlightUiState()
        loadJob = viewModelScope.launch {
            _uiState.value = HighlightUiState(loadReplay())
        }
    }

    private suspend fun loadReplay(): ReplayState =
        when (val window = previewRepository.getPreviewWindow(mapHash)) {
            is DataResult.Failure -> ReplayState.Unavailable(window.error)
            is DataResult.Success -> ReplayState.Open(
                ReplayHighlight(
                    url = "$REPLAY_VIEWER_URL?scoreId=$scoreId&time=${window.data.start.inWholeMilliseconds}",
                    stopAt = window.data.replayEnd,
                ),
            )
        }

    private inline fun updateOpenReplay(transform: (ReplayState.Open) -> ReplayState) {
        _uiState.update { state ->
            val open = state.replay as? ReplayState.Open ?: return
            state.copy(replay = transform(open))
        }
    }
}
