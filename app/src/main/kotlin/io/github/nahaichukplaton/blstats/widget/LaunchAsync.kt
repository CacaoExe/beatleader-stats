package io.github.nahaichukplaton.blstats.widget

import android.content.BroadcastReceiver
import io.github.nahaichukplaton.blstats.background.logFailure
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val TAG = "WidgetReceiver"

/**
 * Выполняет работу приёмника вне главного потока и завершает рассылку, когда работа кончилась.
 *
 * Сбой внутри работы (например, `IOException` из DataStore при нехватке места) только пишется в лог: в `CoroutineScope`
 * без обработчика он уронил бы процесс. `CancellationException` пробрасывается.
 *
 * `goAsync()` возвращает `null` вне системной рассылки (тесты) и в `onDeleted` на Android ниже 15: Glance 1.2.0
 * забирает рассылку в своём `super.onDeleted` и завершает её сам, поэтому процесс могут остановить раньше, чем
 * закончится наша работа. Вызывать `goAsync()` до `super` нельзя: `null` достанется Glance, и он упадёт.
 */
internal fun BroadcastReceiver.launchAsync(dispatcher: CoroutineDispatcher, block: suspend () -> Unit) {
    val pending = goAsync()
    runGuarded(dispatcher, { pending?.finish() }, block)
}

/** Тело [launchAsync] без `goAsync()`: [finish] отдаётся снаружи, чтобы его можно было проверить. */
internal fun runGuarded(dispatcher: CoroutineDispatcher, finish: () -> Unit, block: suspend () -> Unit): Job =
    CoroutineScope(dispatcher).launch {
        try {
            logFailure(TAG, "the widget receiver work", block)
        } finally {
            finish()
        }
    }
