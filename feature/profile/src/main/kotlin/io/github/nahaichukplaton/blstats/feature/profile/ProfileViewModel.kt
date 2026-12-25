package io.github.nahaichukplaton.blstats.feature.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerAwardsRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Профиль читается из базы и сразу показывается, а при открытии и по запросу обновляется из сети.
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playerRepository: PlayerRepository,
    private val myProfileRepository: MyProfileRepository,
    private val awardsRepository: PlayerAwardsRepository,
    private val listPreferences: ListPreferencesRepository,
) : ViewModel() {
    private val playerId: String = checkNotNull(savedStateHandle[ProfileDestination.ARG_PLAYER_ID]) {
        "ProfileDestination.playerId is missing"
    }

    private data class RefreshState(val isRefreshing: Boolean, val error: DataError?)

    private val refreshState = MutableStateFlow(RefreshState(isRefreshing = true, error = null))
    private val chartMode = MutableStateFlow(ChartMode.Rank)

    /** Не поток настройки: иначе профиль ждал бы её чтения. Пока она не прочитана, карточка свёрнута. */
    private val historyExpanded = MutableStateFlow(false)

    /** Карточку истории уже нажимали в этом профиле: сохранённое значение её больше не меняет. */
    private var isHistoryChosen = false
    private var refreshJob: Job? = null
    private var awardsJob: Job? = null

    val uiState: StateFlow<ProfileUiState> = combine(
        playerRepository.observePlayer(playerId),
        playerRepository.observeRankHistory(playerId),
        refreshState,
        combine(chartMode, historyExpanded, awardsRepository.observeAwards(playerId), ::Triple),
        myProfileRepository.myPlayerId,
    ) { player, history, refresh, (mode, expanded, awards), myPlayerId ->
        ProfileUiState(
            playerId = playerId,
            player = player,
            history = history,
            isRefreshing = refresh.isRefreshing,
            error = refresh.error,
            chartMode = mode,
            historyExpanded = expanded,
            isMyProfile = myPlayerId == playerId,
            compareWithId = myPlayerId?.takeIf { it != playerId },
            awards = awards,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ProfileUiState(playerId = playerId, isRefreshing = true),
    )

    init {
        refresh()
        viewModelScope.launch {
            // Не только первое значение: профиль под другим профилем подхватывает выбор, сделанный там.
            listPreferences.profileHistoryExpanded.collect { saved ->
                if (!isHistoryChosen) historyExpanded.value = saved ?: false
            }
        }
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Refresh -> refresh()
            is ProfileEvent.ChartModeSelected -> chartMode.value = event.mode
            is ProfileEvent.HistoryExpandedChanged -> changeHistoryExpanded(event.expanded)
            ProfileEvent.ToggleMyProfile -> toggleMyProfile()
            is ProfileEvent.OpenClan, is ProfileEvent.CompareWithMe -> Unit
        }
    }

    private fun changeHistoryExpanded(expanded: Boolean) {
        isHistoryChosen = true
        historyExpanded.value = expanded
        viewModelScope.launch {
            // Запись доводим до конца, даже если экран закрыли сразу. Сбой записи глотает сам репозиторий.
            withContext(NonCancellable) { listPreferences.setProfileHistoryExpanded(expanded) }
        }
    }

    private fun toggleMyProfile() {
        viewModelScope.launch {
            val pinned = myProfileRepository.myPlayerId.first() == playerId
            myProfileRepository.setMyPlayerId(if (pinned) null else playerId)
        }
    }

    private fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            refreshState.value = RefreshState(isRefreshing = true, error = null)
            val player = async { playerRepository.refreshPlayer(playerId) }
            val history = async { playerRepository.refreshRankHistory(playerId) }
            refreshAwards()
            // Ошибка профиля важнее ошибки истории: от неё зависит, что показывать на экране.
            val error = player.await().errorOrNull() ?: history.await().errorOrNull()
            refreshState.value = RefreshState(isRefreshing = false, error = error)
        }
    }

    /**
     * Значки тяжёлые и второстепенные: живут в своей задаче, не держат индикатор и повторное обновление
     * профиля, ошибка молчит, кэш остаётся. Новое обновление отменяет зависшее предыдущее.
     */
    private fun refreshAwards() {
        awardsJob?.cancel()
        awardsJob = viewModelScope.launch { awardsRepository.refreshAwards(playerId) }
    }

    private fun DataResult<*>.errorOrNull(): DataError? = (this as? DataResult.Failure)?.error

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
