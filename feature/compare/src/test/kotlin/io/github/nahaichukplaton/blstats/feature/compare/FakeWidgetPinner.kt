package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** [WidgetPinner], который запоминает, настройку какого вида открывали, и даёт управлять отказом. */
class FakeWidgetPinner(override val isSupported: Boolean = false) : WidgetPinner {
    val refused = MutableStateFlow(false)

    override val pinRefused: StateFlow<Boolean> = refused

    val configurationKinds = mutableListOf<WidgetKind>()

    override fun startConfiguration(kind: WidgetKind) {
        configurationKinds += kind
    }

    override fun requestPin(kind: WidgetKind): Boolean = true
}
