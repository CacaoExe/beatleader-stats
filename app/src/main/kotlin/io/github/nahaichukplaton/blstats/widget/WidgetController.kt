package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Что фоновой проверке нужно от виджетов (профиля и сравнения); в тестах подменяется. */
interface WidgetController {
    /** Стоит ли хотя бы один виджет (любого вида) на экране. */
    suspend fun exists(): Boolean = widgetIds().isNotEmpty() || compareWidgetIds().isNotEmpty()

    /** `appWidgetId` всех виджетов профиля на экране. */
    suspend fun widgetIds(): List<Int>

    /** `appWidgetId` всех виджетов сравнения на экране. */
    suspend fun compareWidgetIds(): List<Int>

    /** Перерисовывает все виджеты обоих видов. */
    suspend fun update()
}

internal class GlanceWidgetController @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetController {
    override suspend fun widgetIds(): List<Int> {
        val manager = GlanceAppWidgetManager(context)
        return manager.getGlanceIds(BlStatsWidget::class.java).map(manager::getAppWidgetId)
    }

    override suspend fun compareWidgetIds(): List<Int> {
        val manager = GlanceAppWidgetManager(context)
        return manager.getGlanceIds(CompareWidget::class.java).map(manager::getAppWidgetId)
    }

    override suspend fun update() {
        BlStatsWidget().updateAll(context)
        CompareWidget().updateAll(context)
    }
}
