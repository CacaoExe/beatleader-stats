package io.github.nahaichukplaton.blstats.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Минимальный SDK приложения 26, поэтому `requestPinAppWidget` (API 26) доступен без проверки версии. */
@Singleton
internal class SystemWidgetPinner @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetPinner {
    private val manager get() = context.getSystemService(AppWidgetManager::class.java)
    private val refused = MutableStateFlow(false)

    override val isSupported: Boolean
        get() = manager?.isRequestPinAppWidgetSupported == true

    override val pinRefused: StateFlow<Boolean> = refused

    override fun startConfiguration(kind: WidgetKind) {
        refused.value = false
        // Не из Activity, поэтому NEW_TASK (он в интенте); аффинити общий, экран ложится в задачу приложения.
        context.startActivity(
            when (kind) {
                WidgetKind.Profile -> WidgetConfigActivity.newWidgetIntent(context)
                WidgetKind.Compare -> CompareWidgetConfigActivity.newWidgetIntent(context)
            },
        )
    }

    /**
     * На части оболочек (MIUI без разрешения на автозапуск) запрос молча отклоняется, поэтому результат важен;
     * о том, что виджет поставлен, говорит [WidgetPinnedReceiver], который получает `EXTRA_APPWIDGET_ID`.
     * Интент обратного вызова изменяемый (`FLAG_MUTABLE`): система кладёт в него ID нового виджета.
     */
    override fun requestPin(kind: WidgetKind): Boolean {
        val callback = PendingIntent.getBroadcast(
            context,
            kind.ordinal,
            Intent(context, kind.callbackReceiver()),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val accepted = manager?.requestPinAppWidget(
            ComponentName(context, kind.widgetReceiver()),
            null,
            callback,
        ) == true
        refused.value = !accepted
        return accepted
    }
}

/** Приёмник этого вида виджета: его мы просим лаунчер поставить. */
internal fun WidgetKind.widgetReceiver(): Class<*> = when (this) {
    WidgetKind.Profile -> BlStatsWidgetReceiver::class.java
    WidgetKind.Compare -> CompareWidgetReceiver::class.java
}

/** Приёмник, который получает ответ об успешной постановке и принимает ожидающую настройку своего вида. */
internal fun WidgetKind.callbackReceiver(): Class<*> = when (this) {
    WidgetKind.Profile -> WidgetPinnedReceiver::class.java
    WidgetKind.Compare -> ComparePinnedReceiver::class.java
}
