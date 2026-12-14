package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext

/** Смещение строки в начале появления: она въезжает с конца строки. */
private val ListItemEntranceOffset = 32.dp

internal const val ListItemEntranceDurationMillis = 300
internal const val ListItemEntranceBaseDelayMillis = 60L
internal const val ListItemEntranceStepMillis = 40L

/** Номер в пачке ограничен, чтобы нижние строки не ждали долго. */
internal const val ListItemEntranceMaxBatchPosition = 5

private const val MaxStoredBatches = 2

/**
 * Помнит, какие строки списка уже показаны, и считает номера в пачке для лесенки.
 *
 * Решение «играть ли появление» зависит только от ключа: показанная строка, сменившая позицию, заново не
 * появляется (её сдвиг анимирует вызывающий код через `Modifier.animateItem()`).
 *
 * Чистый Kotlin: состояние хранит [ListItemEntranceTracker.Saver], чтобы пережить уход с экрана и возврат.
 */
class ListItemEntranceTracker {
    private val shown = HashSet<String>()
    private var lastKeys: List<String>? = null
    private val batches = LinkedHashMap<Long, MutableList<Int>>()

    /** Владелец списка, для которого накоплены показанные ключи. */
    var scopeKey: String = ""
        private set

    /** Решение без побочных эффектов: строку [key] надо анимировать, если она ещё не показана. */
    fun shouldAnimate(key: String): Boolean = key !in shown

    /** Запоминает, что строка [key] показана. Зовётся только для применённой композиции. */
    fun markShown(key: String) {
        shown += key
    }

    /** Помечает [keys] показанными без анимации: данные из кэша при первом показе экрана. */
    fun markAllShown(keys: Collection<String>) {
        shown += keys
    }

    /** Строка на позиции [index] начинает анимацию в кадре [frameNanos]; пачки хранятся по кадрам, последние две. */
    fun joinBatch(frameNanos: Long, index: Int) {
        batches.getOrPut(frameNanos) { ArrayList() } += index
        while (batches.size > MaxStoredBatches) batches.remove(batches.keys.first())
    }

    /** Строка на позиции [index] отменена и не должна сдвигать соседей по пачке кадра [frameNanos]. */
    fun leaveBatch(frameNanos: Long, index: Int) {
        batches[frameNanos]?.remove(index)
    }

    /**
     * Номер строки на позиции [index] в пачке кадра [frameNanos]: сколько строк этой пачки стоит выше неё,
     * не больше [ListItemEntranceMaxBatchPosition]. Считается по позиции, а не по порядку запуска эффектов,
     * поэтому лесенка идёт сверху вниз. Пачка следующего кадра её не затирает.
     */
    fun batchPosition(frameNanos: Long, index: Int): Int {
        val batch = batches[frameNanos] ?: return 0
        return minOf(batch.count { it < index }, ListItemEntranceMaxBatchPosition)
    }

    /**
     * Список стал [keys]: ключи, которых в нём нет, забываются, и при возвращении играют появление. Ключи,
     * оставшиеся в списке (в том числе ушедшие за экран скроллом), не затрагиваются.
     * Зовётся до композиции элементов списка, но не из неё.
     */
    fun retain(keys: List<String>) {
        if (keys == lastKeys) return
        lastKeys = keys
        shown.retainAll(keys.toHashSet())
    }

    /** Сменился владелец списка ([scopeKey]) — всё показанное забывается. */
    fun reset(scopeKey: String) {
        if (scopeKey == this.scopeKey) return
        this.scopeKey = scopeKey
        shown.clear()
        lastKeys = null
    }

    /** Плоский список для сохранения: ключ владельца, затем показанные ключи. */
    fun toSaved(): List<String> = listOf(scopeKey) + shown

    companion object {
        fun fromSaved(saved: List<String>): ListItemEntranceTracker = ListItemEntranceTracker().apply {
            scopeKey = saved.firstOrNull() ?: ""
            shown += saved.drop(1)
        }

        val Saver: Saver<ListItemEntranceTracker, Any> = listSaver(
            save = { it.toSaved() },
            restore = { fromSaved(it) },
        )
    }
}

/** Трекер появления строк, переживающий смену конфигурации; при смене [scopeKey] забывает всё показанное. */
@Composable
fun rememberListItemEntranceTracker(scopeKey: String): ListItemEntranceTracker {
    val tracker = rememberSaveable(saver = ListItemEntranceTracker.Saver) { ListItemEntranceTracker() }
    tracker.reset(scopeKey)
    return tracker
}

@VisibleForTesting
internal fun listItemEntranceTag(key: String): String = "list_item_entrance/$key"

/** Для тестов: текущая прозрачность строки. Функция, чтобы semantics не читал состояние на каждом кадре. */
@VisibleForTesting
internal val ListItemEntranceAlphaKey = SemanticsPropertyKey<() -> Float>("ListItemEntranceAlpha")

private var SemanticsPropertyReceiver.listItemEntranceAlpha by ListItemEntranceAlphaKey

/**
 * Обёртка строки списка: прозрачная и сдвинутая к концу строки, пока не начнёт появляться, потом за
 * [ListItemEntranceDurationMillis] мс встаёт на место. Решение «играть или нет» принимается один раз на
 * ключ [key] (позиция [index] нужна только для лесенки); уже показанная строка не анимируется.
 */
@Composable
fun ListItemEntrance(
    key: String,
    index: Int,
    tracker: ListItemEntranceTracker,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Решение фиксируется один раз на ключ и не мутирует трекер: отброшенная композиция ничего не пишет.
    val animate = remember(key) { tracker.shouldAnimate(key) }
    val progress = remember(key) { Animatable(if (animate) 0f else 1f) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Выполняется только для применённой композиции.
    SideEffect { tracker.markShown(key) }
    if (animate) {
        LaunchedEffect(key) {
            // Анимации выключены (масштаб 0): animateTo и так прыгает в конец, но delay масштаб не учитывает,
            // и строка была бы невидима до 260 мс. Показываем сразу, до ожидания кадра и лесенки.
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
                progress.snapTo(1f)
                return@LaunchedEffect
            }
            val frame = withFrameNanos { it }
            tracker.joinBatch(frame, index)
            try {
                // К следующему кадру в пачке уже все строки кадра [frame]; пачки соседних кадров раздельные.
                withFrameNanos { }
                val position = tracker.batchPosition(frame, index)
                delay(ListItemEntranceBaseDelayMillis + ListItemEntranceStepMillis * position)
            } finally {
                tracker.leaveBatch(frame, index)
            }
            progress.animateTo(1f, tween(ListItemEntranceDurationMillis, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                val value = progress.value
                val direction = if (isRtl) -1 else 1
                alpha = value
                translationX = (1f - value) * ListItemEntranceOffset.toPx() * direction
            }
            .semantics {
                testTag = listItemEntranceTag(key)
                listItemEntranceAlpha = { progress.value }
            },
    ) {
        content()
    }
}
