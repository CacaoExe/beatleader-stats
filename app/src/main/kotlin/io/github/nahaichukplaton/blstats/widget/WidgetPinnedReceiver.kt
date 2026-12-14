package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.background.BackgroundDispatcher
import io.github.nahaichukplaton.blstats.background.CheckRequester
import kotlinx.coroutines.CoroutineDispatcher

/**
 * Отдаёт только что поставленному виджету ожидающую настройку (см. [WidgetConfigStore.savePending]).
 * Если виджет успел отрисоваться раньше и забрал её сам, ничего не делает.
 */
class PinnedWidgetHandler(
    private val adoptPending: suspend (widgetId: Int) -> Boolean,
    private val widget: WidgetController,
    private val checks: CheckRequester,
) {
    constructor(configs: WidgetConfigStore, widget: WidgetController, checks: CheckRequester) :
        this(configs::adoptPending, widget, checks)

    constructor(configs: CompareWidgetConfigStore, widget: WidgetController, checks: CheckRequester) :
        this(configs::adoptPending, widget, checks)

    suspend fun onPinned(widgetId: Int) {
        if (!adoptPending(widgetId)) return
        // Виджет уже нарисован умолчанием или заглушкой: перерисовываем и грузим данные выбранного игрока.
        widget.update()
        checks.checkNow()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetPinnedEntryPoint {
    fun configs(): WidgetConfigStore

    fun compareConfigs(): CompareWidgetConfigStore

    fun widget(): WidgetController

    fun checks(): CheckRequester

    @BackgroundDispatcher
    fun dispatcher(): CoroutineDispatcher
}

/**
 * Лаунчер сообщает, что виджет поставлен (`successCallback` у `requestPinAppWidget`) и передаёт его
 * `EXTRA_APPWIDGET_ID`: без валидного ID ничего не делаем, иначе показываем подтверждение
 * и отдаём виджету ожидающую настройку.
 * На MIUI обратный вызов может не прийти: тогда настройку забирает первая отрисовка ([WidgetConfigStore.configFor]).
 */
open class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        Toast.makeText(context, R.string.widget_added, Toast.LENGTH_SHORT).show()
        val (handler, dispatcher) = dependencies(context)
        launchAsync(dispatcher) { handler.onPinned(widgetId) }
    }

    /** Зависимости из Hilt; тест подменяет. */
    protected open fun dependencies(context: Context): Pair<PinnedWidgetHandler, CoroutineDispatcher> {
        val entry = EntryPointAccessors
            .fromApplication(context.applicationContext, WidgetPinnedEntryPoint::class.java)
        return PinnedWidgetHandler(entry.configs(), entry.widget(), entry.checks()) to entry.dispatcher()
    }
}

/** То же для виджета сравнения: ожидающую настройку берёт его хранилище, а не профиля. */
class ComparePinnedReceiver : WidgetPinnedReceiver() {
    override fun dependencies(context: Context): Pair<PinnedWidgetHandler, CoroutineDispatcher> {
        val entry = EntryPointAccessors
            .fromApplication(context.applicationContext, WidgetPinnedEntryPoint::class.java)
        return PinnedWidgetHandler(entry.compareConfigs(), entry.widget(), entry.checks()) to entry.dispatcher()
    }
}
