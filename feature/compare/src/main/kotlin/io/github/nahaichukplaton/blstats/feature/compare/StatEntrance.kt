package io.github.nahaichukplaton.blstats.feature.compare

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.coroutines.coroutineContext

/** Смещение строки в начале появления: она опускается сверху вниз на своё место. */
private val StatEntranceOffset = 16.dp

/**
 * Решение о появлении текста карточек победы и показателей.
 *
 * @param pairKey ключ пары с порядком игроков (A>B): при его смене, в том числе при перестановке,
 * анимация начинается заново.
 * @param animate играть ли появление для этой пары; фиксируется при первой композиции пары.
 * @param swap появление запущено перестановкой той же пары (A>B → B>A): тогда двигаются только значения,
 * которые меняют сторону, а подписи, заголовок и сводка остаются на месте (`movesOnSwap` у [statEntrance]).
 */
internal class StatEntrance(val pairKey: String, val animate: Boolean, val swap: Boolean = false)

/**
 * Решение о появлении одной карточки. Играть ли, фиксируется при первой композиции карточки для пары
 * [pairKey]: [shownPair] — пара, которую эта карточка уже показала. Отмечается после применения композиции,
 * не из remember: отброшенная композиция ничего не пишет.
 */
@Composable
internal fun rememberStatEntrance(pairKey: String, shownPair: String, onShown: (String) -> Unit): StatEntrance {
    val entrance = remember(pairKey) {
        StatEntrance(pairKey, animate = pairKey != shownPair, swap = isSwap(shownPair, pairKey))
    }
    SideEffect { onShown(pairKey) }
    return entrance
}

/** Перестановка: ключ сменился, но пара игроков та же в другом порядке. Пустой «показанный» ключ — не она. */
private fun isSwap(shown: String, key: String): Boolean =
    shown.isNotEmpty() && shown != key && shown.split(">").sorted() == key.split(">").sorted()

internal fun statEntranceTag(index: Int): String = "stat_entrance/$index"

/** Тег значения строки показателей: [left] — значение игрока A (слева), иначе B (справа). */
internal fun statEntranceValueTag(index: Int, left: Boolean): String =
    "stat_entrance/$index/${if (left) "a" else "b"}"

/** Для тестов: текущая прозрачность строки. Функция, чтобы semantics не читал состояние на каждом кадре. */
@VisibleForTesting
internal val StatEntranceAlphaKey = SemanticsPropertyKey<() -> Float>("StatEntranceAlpha")

/** Для тестов: текущее смещение строки по вертикали в dp (меньше нуля — выше своего места). */
@VisibleForTesting
internal val StatEntranceOffsetKey = SemanticsPropertyKey<() -> Float>("StatEntranceOffset")

private var SemanticsPropertyReceiver.statEntranceAlpha by StatEntranceAlphaKey
private var SemanticsPropertyReceiver.statEntranceOffset by StatEntranceOffsetKey

/**
 * Строка текста карточки: прозрачная и сдвинутая вверх, пока не придёт её очередь, потом за
 * [MapEntranceDurationMillis] мс проявляется и опускается на место. [index] — номер в общей лесенке сверху вниз.
 * Рисуется через graphicsLayer, поэтому раскладка соседей не двигается. При `entrance == null` не анимируется.
 *
 * @param movesOnSwap двигается ли элемент при перестановке игроков. `false` у подписей, заголовка и сводки: при
 * перестановке они стоят видимыми на месте (если полное появление ещё шло, оно обрывается и они сразу видны).
 * При первом показе и новой паре играют все элементы.
 * @param tag тег для тестов.
 */
@Composable
internal fun Modifier.statEntrance(
    index: Int,
    entrance: StatEntrance?,
    movesOnSwap: Boolean = false,
    tag: String = statEntranceTag(index),
): Modifier {
    if (entrance == null) return this
    val animate = entrance.animate && (movesOnSwap || !entrance.swap)
    val progress = remember(entrance.pairKey) { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(entrance.pairKey) {
            // Масштаб анимаций 0 (анимации выключены): сразу конечное состояние.
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
                progress.snapTo(1f)
            } else {
                delay(MapEntranceBaseDelayMillis + MapEntranceStepMillis * index)
                progress.animateTo(1f, tween(MapEntranceDurationMillis, easing = FastOutSlowInEasing))
            }
        }
    }
    return this
        .graphicsLayer {
            val value = progress.value
            alpha = value
            translationY = -(1f - value) * StatEntranceOffset.toPx()
        }
        .semantics {
            testTag = tag
            statEntranceAlpha = { progress.value }
            statEntranceOffset = { -(1f - progress.value) * StatEntranceOffset.value }
        }
}
