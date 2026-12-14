package io.github.nahaichukplaton.blstats.myprofile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Состояние вкладки «Мой профиль». */
sealed interface MyProfileUiState {
    /** Закреплённый профиль ещё читается из хранилища. */
    data object Loading : MyProfileUiState

    data object NotPinned : MyProfileUiState

    data class Pinned(val playerId: String) : MyProfileUiState
}

sealed interface MyProfileEvent {
    /** Нажата кнопка «Найти игрока»; обрабатывается навигацией, а не ViewModel. */
    data object FindPlayer : MyProfileEvent
}

@HiltViewModel
class MyProfileViewModel @Inject constructor(
    myProfileRepository: MyProfileRepository,
) : ViewModel() {
    val uiState: StateFlow<MyProfileUiState> = myProfileRepository.myPlayerId
        .map { id -> if (id == null) MyProfileUiState.NotPinned else MyProfileUiState.Pinned(id) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = MyProfileUiState.Loading,
        )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
