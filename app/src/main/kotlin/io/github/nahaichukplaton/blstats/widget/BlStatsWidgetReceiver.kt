package io.github.nahaichukplaton.blstats.widget

import androidx.glance.appwidget.GlanceAppWidget

/** Приёмник виджета профиля (общее поведение — в [SyncingWidgetReceiver]). */
open class BlStatsWidgetReceiver : SyncingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BlStatsWidget()

    override suspend fun deleteConfigs(entry: WidgetSchedulerEntryPoint, appWidgetIds: IntArray) {
        appWidgetIds.forEach { entry.configs().delete(it) }
    }
}
