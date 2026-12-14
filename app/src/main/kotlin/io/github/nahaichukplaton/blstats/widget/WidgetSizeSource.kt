package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Откуда экран настройки узнаёт размер уже поставленного виджета; в тестах подменяется. */
interface WidgetSizeSource {
    /** Границы виджета [widgetId] в dp; нули, если система размер не сообщила. */
    fun boundsOf(widgetId: Int): WidgetBounds

    /** Экран сейчас в альбомной ориентации: от неё зависит, какие из границ — размер виджета. */
    fun isLandscape(): Boolean
}

internal class SystemWidgetSizeSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetSizeSource {
    override fun boundsOf(widgetId: Int): WidgetBounds =
        WidgetBounds.from(AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId))

    override fun isLandscape(): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
}
