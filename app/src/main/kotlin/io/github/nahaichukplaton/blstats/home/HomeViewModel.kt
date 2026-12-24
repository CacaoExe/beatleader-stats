package io.github.nahaichukplaton.blstats.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    pinnedComparisonRepository: PinnedComparisonRepository,
    playerRepository: PlayerRepository,
    myProfileRepository: MyProfileRepository,
) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val pinnedLabel: Flow<PinnedComparisonLabel?> = pinnedComparisonRepository.pinned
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

    /**
     * Сбор не останавливается, пока жив ViewModel. С `WhileSubscribed` состояние устарело бы, пока «Главная» закрыта
     * другим экраном: профиль уже закрепили, а при возврате карточка «Find your profile» мелькнула бы.
     */
    val uiState: StateFlow<HomeUiState> = combine(
        pinnedLabel,
        myProfileRepository.myPlayerId,
    ) { label, myPlayerId -> HomeUiState(pinnedComparison = label, showFindProfile = myPlayerId == null) }
        .stateIn(scope = viewModelScope, started = SharingStarted.Lazily, initialValue = HomeUiState())
}
