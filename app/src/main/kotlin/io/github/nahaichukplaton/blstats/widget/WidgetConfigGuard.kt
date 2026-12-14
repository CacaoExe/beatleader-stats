package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/**
 * Экран настройки (он экспортирован) принимает только виджеты своего вида: чужой или выдуманный `EXTRA_APPWIDGET_ID`
 * не должен записать настройку не тому виджету. Без ID (настройка нового виджета из приложения) пропускается.
 *
 * @param provider приёмник, которому принадлежит виджет по данным системы; `null` — системе такой виджет не известен.
 * @param receiver приёмник вида виджета, который настраивает этот экран.
 */
internal fun acceptsWidget(appWidgetId: Int, provider: ComponentName?, receiver: ComponentName): Boolean =
    appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || provider == receiver

/** [acceptsWidget] по данным системы для виджета [appWidgetId] вида [receiver]. */
internal fun Context.acceptsWidget(appWidgetId: Int, receiver: Class<*>): Boolean = acceptsWidget(
    appWidgetId,
    AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider,
    ComponentName(this, receiver),
)
