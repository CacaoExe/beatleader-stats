package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetRefreshEntryPoint {
    fun refresher(): WidgetRefresher
}

/** Кнопка обновления в виджете: ставит разовую проверку (см. [WidgetRefresher]) и перерисовывает виджет. */
class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appContext = context.applicationContext
        val refresher = EntryPointAccessors.fromApplication(appContext, WidgetRefreshEntryPoint::class.java).refresher()
        val widgetId = GlanceAppWidgetManager(appContext).getAppWidgetId(glanceId)
        refresher.refresh(widgetId) { BlStatsWidget().update(context, glanceId) }
    }
}
