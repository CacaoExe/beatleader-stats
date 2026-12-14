package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

/** Масштаб элемента, пока его нажимают. */
const val PressedScale = 0.97f

private const val PressDownMillis = 90
private const val ReleaseDamping = 0.6f

/** Текущий масштаб из [pressScale] для тестов: лямбда, чтобы значение читалось без перекомпозиции. */
@VisibleForTesting
val PressScaleKey = SemanticsPropertyKey<() -> Float>("PressScale")

@VisibleForTesting
var SemanticsPropertyReceiver.pressScaleValue: () -> Float by PressScaleKey

/**
 * Пока элемент нажат ([interactionSource] отдаёт `Press`), он уменьшается до [PressedScale], а когда отпущены все
 * нажатия (`Release` или `Cancel`, например палец ушёл с элемента), пружиной возвращается к 1. Быстрый тап тоже даёт
 * видимое «проседание»: возврат ждёт, пока уменьшение дойдёт до конца. Если анимации выключены
 * (`MotionDurationScale` = 0), масштаб не меняется.
 *
 * Масштабируется только отрисовка (`DrawModifierNode`, значение читается в фазе отрисовки): размеры и область
 * нажатия остаются полными, иначе тап у самого края, удержанный дольше анимации, ушёл бы за уменьшенные границы
 * и `clickable` отменил бы его. Рябь, нарисованная внутри, сжимается вместе с содержимым. Слой
 * (`placeWithLayer`) для этого не годится: он меняет и область нажатия.
 *
 * Источник должен быть тем же, что у `clickable`, и модификатор ставится выше него.
 */
fun Modifier.pressScale(interactionSource: InteractionSource): Modifier =
    this then PressScaleElement(interactionSource)

private class PressScaleElement(private val interactionSource: InteractionSource) :
    ModifierNodeElement<PressScaleNode>() {
    override fun create() = PressScaleNode(interactionSource)

    override fun update(node: PressScaleNode) {
        node.updateSource(interactionSource)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressScale"
        properties["interactionSource"] = interactionSource
    }

    override fun equals(other: Any?): Boolean =
        other is PressScaleElement && other.interactionSource == interactionSource

    override fun hashCode(): Int = interactionSource.hashCode()
}

private class PressScaleNode(private var interactionSource: InteractionSource) :
    Modifier.Node(),
    DrawModifierNode,
    SemanticsModifierNode {
    private var scale = Animatable(1f)
    private val readScale: () -> Float = { scale.value }
    private var collecting: Job? = null

    override fun onAttach() {
        startCollecting()
    }

    override fun onDetach() {
        collecting?.cancel()
        collecting = null
        // Узел может отсоединиться посреди нажатия (деактивация или переиспользование в списке): без сброса он
        // вернулся бы «просевшим». Свежий Animatable заменяет прерванный; readScale и draw читают поле.
        scale = Animatable(1f)
    }

    override fun onReset() {
        // Переиспользование узла (деактивация в списке) сбрасывает состояние, не отсоединяя его.
        collecting?.cancel()
        scale = Animatable(1f)
        collecting = null
        startCollecting()
    }

    fun updateSource(newSource: InteractionSource) {
        if (newSource == interactionSource) return
        interactionSource = newSource
        // Как перезапуск эффекта по новому ключу: прежний сбор (и его анимации) отменяется, масштаб остаётся как есть.
        collecting?.cancel()
        // Отсоединённый узел подхватит новый источник в onAttach.
        if (isAttached) startCollecting()
    }

    private fun startCollecting() {
        val source = interactionSource
        collecting = coroutineScope.launch {
            var down: Job? = null
            var up: Job? = null
            // Активные нажатия (например, второй палец): назад пружиним, только когда отпущены все.
            val active = mutableSetOf<PressInteraction.Press>()
            source.interactions.collect { interaction ->
                val released = when (interaction) {
                    is PressInteraction.Release -> interaction.press
                    is PressInteraction.Cancel -> interaction.press
                    else -> null
                }
                if (interaction is PressInteraction.Press) {
                    active += interaction
                    up?.cancel()
                    if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f) {
                        down = launch { scale.animateTo(PressedScale, tween(PressDownMillis)) }
                    }
                } else if (released != null && active.remove(released) && active.isEmpty()) {
                    val pending = down
                    up?.cancel()
                    up = launch {
                        pending?.join()
                        scale.animateTo(1f, spring(ReleaseDamping, Spring.StiffnessMedium))
                    }
                }
            }
        }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        pressScaleValue = readScale
    }

    override fun ContentDrawScope.draw() {
        val value = scale.value
        scale(value, value) { this@draw.drawContent() }
    }
}
