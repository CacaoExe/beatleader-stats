package io.github.nahaichukplaton.blstats.feature.compare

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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import kotlinx.coroutines.delay

/** Смещение карточки в начале появления: она въезжает с конца строки. */
private val MapEntranceOffset = 32.dp

internal const val MapEntranceDurationMillis = 300
internal const val MapEntranceBaseDelayMillis = 60L
internal const val MapEntranceStepMillis = 40L

/** Номер в пачке ограничен, чтобы нижние карточки не ждали долго. */
internal const val MapEntranceMaxBatchPosition = 5

private const val MaxStoredBatches = 2

/**
 * Помнит, на какой позиции каждая карта была показана в последний раз, и считает номера в пачке для лесенки.
 *
 * Чистый Kotlin: состояние хранит [MapEntranceTracker.Saver], чтобы пережить уход в профиль и возврат.
 */
internal class MapEntranceTracker {
    private val shown = HashMap<String, Int>()
    private var lastKeys: List<String>? = null
    private val batches = LinkedHashMap<Long, MutableList<Int>>()

    /** Пара игроков, для которой накоплены [shown]. */
    var pairKey: String = ""
        private set

    /** Решение без побочных эффектов: карту [key] на позиции [index] надо анимировать (новая или другая позиция). */
    fun shouldAnimate(key: String, index: Int): Boolean = shown[key] != index

    /** Запоминает, что карта [key] показана на позиции [index]. Зовётся только для применённой композиции. */
    fun markShown(key: String, index: Int) {
        shown[key] = index
    }

    /** Карточка на позиции [index] начинает анимацию в кадре [frameNanos]; пачки хранятся по кадрам, последние две. */
    fun joinBatch(frameNanos: Long, index: Int) {
        batches.getOrPut(frameNanos) { ArrayList() } += index
        while (batches.size > MaxStoredBatches) batches.remove(batches.keys.first())
    }

    /** Карточка на позиции [index] отменена и не должна сдвигать соседей по пачке кадра [frameNanos]. */
    fun leaveBatch(frameNanos: Long, index: Int) {
        batches[frameNanos]?.remove(index)
    }

    /**
     * Номер карточки на позиции [index] в пачке кадра [frameNanos]: сколько карточек этой пачки стоит выше неё,
     * не больше [MapEntranceMaxBatchPosition]. Считается по позиции, а не по порядку запуска эффектов: при
     * перестановке существующие карточки пересобираются в произвольном порядке. Пачка следующего кадра её не
     * затирает.
     */
    fun batchPosition(frameNanos: Long, index: Int): Int {
        val batch = batches[frameNanos] ?: return 0
        return minOf(batch.count { it < index }, MapEntranceMaxBatchPosition)
    }

    /**
     * Список карт стал [keys]: карты, которых в нём нет, забываются, и при возвращении играют появление даже на
     * прежней позиции. Карты, оставшиеся в списке (в том числе ушедшие за экран скроллом), не затрагиваются.
     * Зовётся до композиции элементов списка, но не из неё.
     */
    fun retain(keys: List<String>) {
        if (keys == lastKeys) return
        lastKeys = keys
        shown.keys.retainAll(keys.toHashSet())
    }

    /** Сменилась пара игроков — всё показанное забывается. */
    fun usePair(key: String) {
        if (key == pairKey) return
        pairKey = key
        shown.clear()
    }

    /** Плоский список для сохранения: ключ пары, затем пары «ключ карты, индекс». */
    fun toSaved(): List<Any> = buildList {
        add(pairKey)
        shown.forEach { (key, index) ->
            add(key)
            add(index)
        }
    }

    companion object {
        fun fromSaved(saved: List<Any>): MapEntranceTracker = MapEntranceTracker().apply {
            pairKey = saved.firstOrNull() as? String ?: ""
            for (i in 1 until saved.size - 1 step 2) {
                shown[saved[i] as String] = saved[i + 1] as Int
            }
        }

        val Saver: Saver<MapEntranceTracker, Any> = listSaver(
            save = { it.toSaved() },
            restore = { fromSaved(it) },
        )
    }
}

/** Ключ пары игроков без учёта порядка: обмен местами трекер не сбрасывает. */
internal fun mapEntrancePairKey(idA: String, idB: String): String = listOf(idA, idB).sorted().joinToString("|")

/** Ключ строки карты в списке. */
internal fun MapComparison.rowKey(): String = "${key.hash}/${key.difficulty}/${key.mode}"

internal fun mapEntranceTag(rowKey: String): String = "map_entrance/$rowKey"

/** Для тестов: текущая прозрачность строки. Функция, чтобы semantics не читал состояние на каждом кадре. */
@VisibleForTesting
internal val MapEntranceAlphaKey = SemanticsPropertyKey<() -> Float>("MapEntranceAlpha")

private var SemanticsPropertyReceiver.mapEntranceAlpha by MapEntranceAlphaKey

/**
 * Обёртка строки карты: прозрачная и сдвинутая к концу строки, пока не начнёт появляться, потом за
 * [MapEntranceDurationMillis] мс встаёт на место. Решение «играть или нет» принимается один раз на пару
 * (ключ, [index]); перемещения со старого места нет, пропадающие строки исчезают сразу.
 */
@Composable
internal fun MapEntrance(
    rowKey: String,
    index: Int,
    tracker: MapEntranceTracker,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Решение фиксируется один раз на (ключ, позицию) и не мутирует трекер: отброшенная композиция ничего не пишет.
    val animate = remember(rowKey, index) { tracker.shouldAnimate(rowKey, index) }
    val progress = remember(rowKey, index) { Animatable(if (animate) 0f else 1f) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Выполняется только для применённой композиции.
    SideEffect { tracker.markShown(rowKey, index) }
    if (animate) {
        LaunchedEffect(rowKey, index) {
            val frame = withFrameNanos { it }
            tracker.joinBatch(frame, index)
            try {
                // К следующему кадру в пачке уже все карточки кадра [frame]; пачки соседних кадров раздельные.
                withFrameNanos { }
                val position = tracker.batchPosition(frame, index)
                delay(MapEntranceBaseDelayMillis + MapEntranceStepMillis * position)
            } finally {
                tracker.leaveBatch(frame, index)
            }
            progress.animateTo(1f, tween(MapEntranceDurationMillis, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                val value = progress.value
                val direction = if (isRtl) -1 else 1
                alpha = value
                translationX = (1f - value) * MapEntranceOffset.toPx() * direction
            }
            .semantics {
                testTag = mapEntranceTag(rowKey)
                mapEntranceAlpha = { progress.value }
            },
    ) {
        content()
    }
}
