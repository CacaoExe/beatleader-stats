package io.github.nahaichukplaton.blstats.feature.compare

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Действие «Add widget» экрана «Сравнение»: виджет показывает закреплённую пару, поэтому ставят его только при
 * закреплении. Отдельно от [CompareViewModel], чтобы тот не рос.
 */
@HiltViewModel
class CompareWidgetViewModel @Inject constructor(
    private val pinned: PinnedComparisonRepository,
    private val pinner: WidgetPinner,
) : ViewModel() {
    /** Умеет ли лаунчер принять запрос; без этого кнопки нет. */
    val isSupported: Boolean get() = pinner.isSupported

    /** Отказал ли лаунчер в последнем запросе постановки (его делает экран настройки виджета). */
    val pinRefused: StateFlow<Boolean> get() = pinner.pinRefused

    fun addWidget() {
        viewModelScope.launch {
            if (pinned.pinned.first() != null) pinner.startConfiguration(WidgetKind.Compare)
        }
    }
}
