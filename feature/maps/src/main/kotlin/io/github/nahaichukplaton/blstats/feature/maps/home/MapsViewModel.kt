package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Большие карточки первого экрана. */
enum class MapsCard { Ranked, Trending, Curated }

/**
 * @property covers ссылки на обложки первых карт раздела, не больше [MapsViewModel.CoverCount]. Раздела нет, пока он
 * грузится или если он не загрузился: карточка работает и без обложек.
 */
data class MapsUiState(val covers: Map<MapsCard, List<String>> = emptyMap())

sealed interface MapsEvent {
    /** Экран показан, в том числе после возврата: недостающие обложки грузятся заново. */
    data object Shown : MapsEvent

    /** Остальные события обрабатывает навигация. */
    data class OpenCard(val card: MapsCard) : MapsEvent
    data object OpenAllMaps : MapsEvent
    data object OpenEvents : MapsEvent
    data object OpenPlaylists : MapsEvent
}

@HiltViewModel
class MapsViewModel @Inject constructor(private val catalog: MapCatalogRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(MapsUiState())
    val uiState: StateFlow<MapsUiState> = _uiState.asStateFlow()

    private val loading = mutableMapOf<MapsCard, Job>()

    fun onEvent(event: MapsEvent) {
        when (event) {
            MapsEvent.Shown -> MapsCard.entries.forEach(::loadCovers)
            is MapsEvent.OpenCard, MapsEvent.OpenAllMaps, MapsEvent.OpenEvents, MapsEvent.OpenPlaylists -> Unit
        }
    }

    private fun loadCovers(card: MapsCard) {
        if (card in _uiState.value.covers || loading[card]?.isActive == true) return
        loading[card] = viewModelScope.launch {
            val maps = firstMaps(card) ?: return@launch
            val covers = maps.mapNotNull { it.info.coverUrl }.take(CoverCount)
            _uiState.update { it.copy(covers = it.covers + (card to covers)) }
        }
    }

    private suspend fun firstMaps(card: MapsCard): List<BeatMap>? = when (card) {
        MapsCard.Ranked -> catalog.getFirstMaps(MapListSection.Ranked, RequestedCount).dataOrNull()
        MapsCard.Curated -> catalog.getFirstMaps(MapListSection.Curated, RequestedCount).dataOrNull()
        MapsCard.Trending -> catalog.getTrending(TrendingKind.Today, RequestedCount).dataOrNull()?.map { it.map }
    }

    companion object {
        /** Сколько обложек помещается в карточку. */
        const val CoverCount = 3

        /** Карт просим с запасом: у некоторых обложки нет. */
        private const val RequestedCount = 6
    }
}

private fun <T> DataResult<T>.dataOrNull(): T? = (this as? DataResult.Success)?.data
