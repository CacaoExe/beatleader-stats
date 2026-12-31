package io.github.nahaichukplaton.blstats.feature.maps.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Сколько после нажатия Retry держатся заглушки. Без сети новый сбой приходит сразу, и без этой паузы кажется, что
 * кнопка не сработала.
 */
internal const val RetryHoldMillis = 400L

/** Выполняет [block]; при повторе ([isRetry]) отдаёт ответ не раньше чем через [RetryHoldMillis]. */
internal suspend fun <T> holdRetry(isRetry: Boolean, block: suspend () -> T): T = coroutineScope {
    val pause = launch { if (isRetry) delay(RetryHoldMillis) }
    block().also { pause.join() }
}

/** То же для постраничных списков: их повторяет `LazyPagingItems`, а не ViewModel, поэтому заглушки держит экран. */
@Stable
internal class RetryHold(private val scope: CoroutineScope) {
    /** Пока `true`, вместо списка и его состояний показываются заглушки. */
    var isActive by mutableStateOf(false)
        private set
    private var job: Job? = null

    fun start() {
        job?.cancel()
        isActive = true
        job = scope.launch {
            delay(RetryHoldMillis)
            isActive = false
        }
    }
}

/** @param items список, к которому относится повтор: у другого списка пауза своя. */
@Composable
internal fun rememberRetryHold(items: Any?): RetryHold {
    val scope = rememberCoroutineScope()
    return remember(items, scope) { RetryHold(scope) }
}
