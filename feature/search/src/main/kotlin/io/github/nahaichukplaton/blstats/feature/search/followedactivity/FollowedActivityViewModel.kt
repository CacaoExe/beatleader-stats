package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.FollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Пауза между обновлениями списка, пока идёт загрузка: ответы собираются в пачки для лесенки появления. */
internal const val ListThrottleMillis = 150L

/**
 * Активность подписок закреплённого профиля.
 *
 * Лента обновляется при открытии, рейтинг — при первом переходе на его вкладку, но только если данные
 * несвежие (см. [FollowedActivityRepository.isScoresFresh]); свайп и «Повторить» обновляют всегда. Списки
 * читаются из базы с самого открытия, поэтому снимок кэша (`cachedKeys`) каждой вкладки снят до её обновления.
 */
@HiltViewModel
class FollowedActivityViewModel @Inject constructor(
    private val repository: FollowedActivityRepository,
    myProfileRepository: MyProfileRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(FollowedActivityUiState())
    val uiState: StateFlow<FollowedActivityUiState> = _uiState.asStateFlow()

    private var ownerId: String? = null
    private val refreshJobs = mutableMapOf<FollowedActivityTab, Job>()
    private val observers = mutableListOf<Job>()

    init {
        viewModelScope.launch {
            myProfileRepository.myPlayerId.distinctUntilChanged().collect(::onOwnerChanged)
        }
    }

    fun onEvent(event: FollowedActivityEvent) {
        when (event) {
            is FollowedActivityEvent.TabSelected -> {
                _uiState.update { it.copy(tab = event.tab) }
                if (event.tab == FollowedActivityTab.Ranking && !_uiState.value.ranking.hasRefreshed) {
                    refreshIfStale(FollowedActivityTab.Ranking)
                }
            }
            FollowedActivityEvent.Refresh -> refresh(_uiState.value.tab)
        }
    }

    /** Списки прежнего профиля чужие для нового: убираются сразу, их обновления отменяются. */
    private fun onOwnerChanged(playerId: String?) {
        refreshJobs.values.forEach(Job::cancel)
        refreshJobs.clear()
        observers.forEach(Job::cancel)
        observers.clear()
        ownerId = playerId
        _uiState.update {
            FollowedActivityUiState(
                owner = if (playerId == null) FollowedOwner.NotPinned else FollowedOwner.Pinned(playerId),
                tab = it.tab,
            )
        }
        if (playerId == null) return
        observers += viewModelScope.launch {
            observe(
                flow = repository.observeScores(playerId),
                keyOf = { it.listKey() },
                update = { items, keys -> _uiState.update { s -> s.copy(scores = s.scores.withItems(items, keys)) } },
                isLoading = { _uiState.value.scores.isLoading },
                // Обновление начинается после снимка кэша, иначе ранние ответы попали бы в «кэш».
                onFirst = { refreshIfStale(FollowedActivityTab.Scores) },
            )
        }
        observers += viewModelScope.launch {
            observe(
                flow = repository.observeRanking(playerId),
                keyOf = { it.listKey() },
                update = { items, keys -> _uiState.update { s -> s.copy(ranking = s.ranking.withItems(items, keys)) } },
                isLoading = { _uiState.value.ranking.isLoading },
                // Вкладка рейтинга уже открыта (смена профиля на ней): само обновление уже не придёт.
                onFirst = {
                    if (_uiState.value.tab == FollowedActivityTab.Ranking) {
                        refreshIfStale(FollowedActivityTab.Ranking)
                    }
                },
            )
        }
    }

    /**
     * Первое значение (кэш) проходит сразу, остальные — не чаще раза в [ListThrottleMillis], пока идёт загрузка.
     * `conflate` оставляет только свежее значение, поэтому последнее всегда доходит.
     */
    private suspend fun <T> observe(
        flow: Flow<List<T>>,
        keyOf: (T) -> String,
        update: (List<T>, Set<String>) -> Unit,
        isLoading: () -> Boolean,
        onFirst: () -> Unit,
    ) {
        var first = true
        flow.conflate().collect { items ->
            update(items, items.mapTo(HashSet(), keyOf))
            if (first) {
                first = false
                onFirst()
            } else if (isLoading()) {
                delay(ListThrottleMillis)
            }
        }
    }

    /**
     * Обновляет вкладку всегда: свайп вниз и «Повторить». Если уже идёт обновление, кружок ждёт его конца.
     * Если в этот момент [refreshIfStale] ещё проверяет свежесть, он увидит `isUserRefreshing` и не пропустит
     * обновление.
     */
    private fun refresh(tab: FollowedActivityTab) {
        val owner = ownerId ?: return
        updateTab(tab) { it.copy(isUserRefreshing = true) }
        if (refreshJobs[tab]?.isActive == true) return
        refreshJobs[tab] = viewModelScope.launch { runRefresh(tab, owner) }
    }

    /**
     * Обновляет вкладку при открытии, только если данные несвежие (старше 10 минут), не загружались или
     * кэш пуст. Свежие данные остаются как есть: полосы загрузки нет, список сразу из кэша. Исключение: пока
     * шла проверка свежести, пользователь потянул вкладку (`isUserRefreshing`), тогда обновление идёт всё равно.
     */
    private fun refreshIfStale(tab: FollowedActivityTab) {
        val owner = ownerId ?: return
        if (refreshJobs[tab]?.isActive == true) return
        refreshJobs[tab] = viewModelScope.launch {
            val fresh = when (tab) {
                FollowedActivityTab.Scores -> repository.isScoresFresh(owner)
                FollowedActivityTab.Ranking -> repository.isRankingFresh(owner)
            }
            val cached = when (tab) {
                FollowedActivityTab.Scores -> _uiState.value.scores.items.isNotEmpty()
                FollowedActivityTab.Ranking -> _uiState.value.ranking.items.isNotEmpty()
            }
            val userPulled = when (tab) {
                FollowedActivityTab.Scores -> _uiState.value.scores.isUserRefreshing
                FollowedActivityTab.Ranking -> _uiState.value.ranking.isUserRefreshing
            }
            if (fresh && cached && !userPulled) {
                updateTab(tab) { it.copy(hasRefreshed = true, isUserRefreshing = false) }
            } else {
                runRefresh(tab, owner)
            }
        }
    }

    private suspend fun runRefresh(tab: FollowedActivityTab, owner: String) {
        updateTab(tab) { it.copy(isLoading = true, progress = null, error = null) }
        val progress = when (tab) {
            FollowedActivityTab.Scores -> repository.refreshScores(owner)
            FollowedActivityTab.Ranking -> repository.refreshRanking(owner)
        }
        progress.collect { value ->
            updateTab(tab) { it.copy(progress = value, error = value.error) }
        }
        updateTab(tab) { it.copy(isLoading = false, isUserRefreshing = false, hasRefreshed = true) }
    }

    private fun updateTab(tab: FollowedActivityTab, transform: (FollowedTabState<*>) -> FollowedTabState<*>) {
        _uiState.update { state ->
            when (tab) {
                FollowedActivityTab.Scores -> state.copy(scores = state.scores.transformed(transform))
                FollowedActivityTab.Ranking -> state.copy(ranking = state.ranking.transformed(transform))
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> FollowedTabState<T>.transformed(
        transform: (FollowedTabState<*>) -> FollowedTabState<*>,
    ): FollowedTabState<T> = (transform(this) as FollowedTabState<T>).copy(items = items, cachedKeys = cachedKeys)

    private fun <T> FollowedTabState<T>.withItems(items: List<T>, keys: Set<String>): FollowedTabState<T> =
        copy(items = items, cachedKeys = cachedKeys ?: keys)
}
