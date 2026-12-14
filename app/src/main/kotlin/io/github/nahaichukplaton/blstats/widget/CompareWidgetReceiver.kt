package io.github.nahaichukplaton.blstats.widget

import androidx.glance.appwidget.GlanceAppWidget

/** Приёмник виджета сравнения (общее поведение — в [SyncingWidgetReceiver]). */
open class CompareWidgetReceiver : SyncingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CompareWidget()

    override suspend fun deleteConfigs(entry: WidgetSchedulerEntryPoint, appWidgetIds: IntArray) {
        appWidgetIds.forEach { entry.compareConfigs().delete(it) }
    }
}
