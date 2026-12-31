package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.feature.maps.component.holdRetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface TrendingContent {
    data object Loading : TrendingContent
    data class Loaded(val maps: List<TrendingMap>) : TrendingContent
    data class Failed(val error: DataError) : TrendingContent
}

/**
 * @property sections все подборки; порядок на экране задаёт [TrendingKind].
 * @property expanded подборки, раскрытые кнопкой «Show more».
 */
data class TrendingUiState(
    val sections: Map<TrendingKind, TrendingContent> = TrendingKind.entries.associateWith { TrendingContent.Loading },
    val expanded: Set<TrendingKind> = emptySet(),
) {
    /**
     * Что показывать на месте подборок. Пока не загрузилась ни одна и хотя бы одна ещё грузится, упавшие выглядят
     * как загрузка: иначе без сети перед общей ошибкой мелькали бы ошибки отдельных подборок.
     */
    val visibleSections: Map<TrendingKind, TrendingContent>
        get() {
            val waiting = sections.values.none { it is TrendingContent.Loaded } &&
                sections.values.any { it is TrendingContent.Loading }
            return if (waiting) sections.mapValues { TrendingContent.Loading } else sections
        }

    /** Ошибка на весь экран: есть, только если не загрузилась ни одна подборка. */
    val commonError: DataError?
        get() {
            val failures = sections.values.filterIsInstance<TrendingContent.Failed>()
            return failures.firstOrNull()?.error.takeIf { failures.size == sections.size }
        }
}

sealed interface TrendingEvent {
    /** Нажата карта; обрабатывается навигацией. */
    data class OpenMap(val map: BeatMap) : TrendingEvent
    data class ExpandToggled(val kind: TrendingKind) : TrendingEvent
    data class Retry(val kind: TrendingKind) : TrendingEvent

    /** Повтор общей ошибки: заново грузятся все подборки. */
    data object RetryAll : TrendingEvent
}

@HiltViewModel
class TrendingViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val catalog: MapCatalogRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TrendingUiState(expanded = savedExpanded()))
    val uiState: StateFlow<TrendingUiState> = _uiState.asStateFlow()

    init {
        TrendingKind.entries.forEach { load(it, isRetry = false) }
    }

    fun onEvent(event: TrendingEvent) {
        when (event) {
            is TrendingEvent.OpenMap -> Unit
            is TrendingEvent.ExpandToggled -> toggle(event.kind)
            is TrendingEvent.Retry -> retry(setOf(event.kind))
            TrendingEvent.RetryAll -> retry(TrendingKind.entries.toSet())
        }
    }

    private fun toggle(kind: TrendingKind) {
        _uiState.update { it.copy(expanded = if (kind in it.expanded) it.expanded - kind else it.expanded + kind) }
        savedStateHandle[KEY_EXPANDED] = ArrayList(_uiState.value.expanded.map { it.name })
    }

    private fun savedExpanded(): Set<TrendingKind> {
        val names = savedStateHandle.get<ArrayList<String>>(KEY_EXPANDED).orEmpty()
        return TrendingKind.entries.filter { it.name in names }.toSet()
    }

    /** Повторяет только то, что не загрузилось: второе нажатие, пока подборка грузится, ничего не меняет. */
    private fun retry(kinds: Set<TrendingKind>) {
        val failed = kinds.filter { _uiState.value.sections[it] is TrendingContent.Failed }
        // Все сразу, иначе вместо общей ошибки мелькнут ошибки отдельных подборок.
        _uiState.update { it.copy(sections = it.sections + failed.associateWith { TrendingContent.Loading }) }
        failed.forEach { load(it, isRetry = true) }
    }

    private fun load(kind: TrendingKind, isRetry: Boolean) {
        viewModelScope.launch {
            val content = when (val result = holdRetry(isRetry) { catalog.getTrending(kind) }) {
                is DataResult.Success -> TrendingContent.Loaded(result.data)
                is DataResult.Failure -> TrendingContent.Failed(result.error)
            }
            _uiState.update { it.copy(sections = it.sections + (kind to content)) }
        }
    }

    private companion object {
        const val KEY_EXPANDED = "expanded"
    }
}
