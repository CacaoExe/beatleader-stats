package io.github.nahaichukplaton.blstats.feature.settings

import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeWidgetPinner(override val isSupported: Boolean = false, var result: Boolean = true) : WidgetPinner {
    private val refused = MutableStateFlow(false)

    override val pinRefused: StateFlow<Boolean> = refused

    var requests = 0
        private set

    /** Виды, настройку которых открывали, по порядку. */
    val configurationKinds = mutableListOf<WidgetKind>()

    override fun startConfiguration(kind: WidgetKind) {
        configurationKinds += kind
        refused.value = false
    }

    override fun requestPin(kind: WidgetKind): Boolean {
        requests++
        refused.value = !result
        return result
    }
}
