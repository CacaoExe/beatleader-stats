package io.github.nahaichukplaton.blstats.widget

import android.content.BroadcastReceiver
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.background.BackgroundDispatcher
import io.github.nahaichukplaton.blstats.background.WorkScheduler
import kotlinx.coroutines.CoroutineDispatcher

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetSchedulerEntryPoint {
    fun scheduler(): WorkScheduler

    fun configs(): WidgetConfigStore

    fun compareConfigs(): CompareWidgetConfigStore

    @BackgroundDispatcher
    fun dispatcher(): CoroutineDispatcher
}

/**
 * Приёмник виджета. Первый поставленный виджет включает фоновую проверку и просит одну проверку сразу (данные для него
 * появляются только после загрузки); последний снятый — выключает её, если уведомления тоже не нужны. Настройки
 * снятых виджетов не копим: какое хранилище чистить, решает наследник ([deleteConfigs]).
 */
abstract class SyncingWidgetReceiver : GlanceAppWidgetReceiver() {
    internal abstract suspend fun deleteConfigs(entry: WidgetSchedulerEntryPoint, appWidgetIds: IntArray)

    /** Зависимости из Hilt; тест подменяет. */
    internal open fun entryPoint(context: Context): WidgetSchedulerEntryPoint =
        EntryPointAccessors.fromApplication(context.applicationContext, WidgetSchedulerEntryPoint::class.java)

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        syncSchedule(context, checkNow = true)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val entry = entryPoint(context)
        // Порядок важен: сначала `super` (там Glance забирает рассылку), потом наш запуск, см. `launchAsync`.
        launchAsync(entry.dispatcher()) { deleteConfigs(entry, appWidgetIds) }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        syncSchedule(context, checkNow = false)
    }

    private fun BroadcastReceiver.syncSchedule(context: Context, checkNow: Boolean) {
        val entry = entryPoint(context)
        launchAsync(entry.dispatcher()) {
            entry.scheduler().sync()
            if (checkNow) entry.scheduler().checkNow()
        }
    }
}
