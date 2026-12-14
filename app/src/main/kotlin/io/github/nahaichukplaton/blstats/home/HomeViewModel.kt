package io.github.nahaichukplaton.blstats.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    pinnedComparisonRepository: PinnedComparisonRepository,
    playerRepository: PlayerRepository,
) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = pinnedComparisonRepository.pinned
        .flatMapLatest { pinned ->
            if (pinned == null) {
                flowOf(null)
            } else {
                combine(
                    playerRepository.observePlayer(pinned.playerAId),
                    playerRepository.observePlayer(pinned.playerBId),
                ) { playerA, playerB ->
                    if (playerA != null && playerB != null) PinnedComparisonLabel(playerA.name, playerB.name) else null
                }
            }
        }
        .map(::HomeUiState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = HomeUiState(),
        )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
