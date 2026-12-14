package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

sealed interface ClanRankingEvent {
    /** Нажата строка клана; обрабатывается навигацией. */
    data class OpenClan(val tag: String) : ClanRankingEvent
}

@HiltViewModel
class ClanRankingViewModel @Inject constructor(
    clanRepository: ClanRepository,
) : ViewModel() {
    /** Рейтинг кланов постранично; повтор после ошибки идёт через `LazyPagingItems.retry`. */
    val clans: Flow<PagingData<ClanSummary>> = clanRepository.observeClans().cachedIn(viewModelScope)
}
