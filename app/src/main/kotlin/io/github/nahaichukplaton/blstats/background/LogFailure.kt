package io.github.nahaichukplaton.blstats.background

import android.util.Log
import kotlinx.coroutines.CancellationException

/**
 * Выполняет [block]; сбой только пишется в лог (`Log.w`, тег [tag], что делали — [what]), результат тогда `null`.
 * `CancellationException` пробрасывается. Нужен там, где необработанное исключение в `CoroutineScope` без
 * обработчика убило бы процесс, а работа не стоит того (запись в хранилище, перерисовка, постановка проверки).
 */
@Suppress("TooGenericExceptionCaught")
internal suspend fun <T> logFailure(tag: String, what: String, block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.w(tag, "$what failed", e)
    null
}
