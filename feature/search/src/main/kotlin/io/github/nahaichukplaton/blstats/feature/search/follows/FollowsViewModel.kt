package io.github.nahaichukplaton.blstats.feature.search.follows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Подписки и подписчики закреплённого профиля. Подписчики грузятся, только когда открыта их вкладка. */
@HiltViewModel
class FollowsViewModel @Inject constructor(
    private val playerRepository: PlayerRepository,
    myProfileRepository: MyProfileRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FollowsUiState())
    val uiState: StateFlow<FollowsUiState> = _uiState.asStateFlow()

    private var myPlayerId: String? = null
    private val jobs = mutableMapOf<FollowsTab, Job>()

    init {
        viewModelScope.launch {
            myProfileRepository.myPlayerId.distinctUntilChanged().collect { playerId ->
                myPlayerId = playerId
                resetLists(playerId)
            }
        }
    }

    fun onEvent(event: FollowsEvent) {
        when (event) {
            is FollowsEvent.TabSelected -> selectTab(event.tab)
            FollowsEvent.Retry -> {
                val state = _uiState.value
                if (state.visible is FollowsList.Failed) load(state.tab)
            }
        }
    }

    /** Списки прежнего профиля чужие для нового: убираются сразу, а их запросы отменяются. */
    private fun resetLists(playerId: String?) {
        jobs.values.forEach(Job::cancel)
        jobs.clear()
        val initial = if (playerId == null) FollowsList.NoProfile else FollowsList.Loading
        _uiState.update { it.copy(following = initial, followers = initial) }
        if (playerId != null) load(_uiState.value.tab)
    }

    private fun selectTab(tab: FollowsTab) {
        _uiState.update { it.copy(tab = tab) }
        val state = _uiState.value
        // Loading без задачи — список ещё не запрашивали для этого профиля.
        if (myPlayerId != null && state.visible == FollowsList.Loading && jobs[tab]?.isActive != true) load(tab)
    }

    private fun load(tab: FollowsTab) {
        val playerId = myPlayerId ?: return
        jobs[tab]?.cancel()
        setList(tab, FollowsList.Loading)
        jobs[tab] = viewModelScope.launch {
            val result = when (tab) {
                FollowsTab.Following -> playerRepository.following(playerId)
                FollowsTab.Followers -> playerRepository.followers(playerId)
            }
            setList(
                tab,
                when (result) {
                    is DataResult.Success -> FollowsList.Loaded(result.data)
                    is DataResult.Failure -> FollowsList.Failed(result.error)
                },
            )
        }
    }

    private fun setList(tab: FollowsTab, list: FollowsList) {
        _uiState.update {
            when (tab) {
                FollowsTab.Following -> it.copy(following = list)
                FollowsTab.Followers -> it.copy(followers = list)
            }
        }
    }
}
