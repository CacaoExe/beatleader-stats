package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

private const val PinBounceScale = 1.25f
private const val UnpinTiltDegrees = -25f

private val PinKickSpec = spring<Float>(stiffness = Spring.StiffnessHigh)
private val PinSettleSpec =
    spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)

/** Масштаб иконки булавки для тестов. */
@VisibleForTesting
internal val PinScaleKey = SemanticsPropertyKey<() -> Float>("PinScale")

/** Угол наклона иконки булавки для тестов. */
@VisibleForTesting
internal val PinRotationKey = SemanticsPropertyKey<() -> Float>("PinRotation")

private var SemanticsPropertyReceiver.pinScale by PinScaleKey
private var SemanticsPropertyReceiver.pinRotation by PinRotationKey

/** Доля заливки булавки для тестов: 0 — контур, 1 — закреплённая иконка. */
@VisibleForTesting
internal val PinFillKey = SemanticsPropertyKey<() -> Float>("PinFill")

private var SemanticsPropertyReceiver.pinFill by PinFillKey

/** Сколько живёт «взвод»: за это время смена `pinned` после действия должна дойти до кнопки. */
private const val ArmTimeoutNanos = 1_000_000_000L

/**
 * «Взвод» анимации булавки: она играет, только когда `pinned` стал ожидаемым значением вскоре после действия
 * пользователя (нажатие на саму булавку или «Отменить» в снекбаре). Смена `pinned` сама по себе (например, загрузка
 * из DataStore) идёт без анимации. Кнопка взводит состояние при нажатии; экран передаёт то же состояние и взводит его
 * на пути «Отменить».
 */
@Stable
class PinToggleState {
    internal var expected by mutableStateOf<Boolean?>(null)
        private set
    internal var token by mutableIntStateOf(0)
        private set

    /** Ближайшая смена `pinned` на [expectedPinned] (в течение секунды) проиграет анимацию. */
    fun arm(expectedPinned: Boolean) {
        expected = expectedPinned
        token++
    }

    internal fun disarm() {
        expected = null
    }
}

/** Состояние, которое экран передаёт вниз, если булавка лежит глубоко и явный параметр тянуть неудобно. */
val LocalPinToggleState = compositionLocalOf<PinToggleState?> { null }

@Composable
fun rememberPinToggleState(): PinToggleState = remember { PinToggleState() }

/**
 * Кнопка-булавка «Закрепить / Открепить». Описание для TalkBack называет действие, которое
 * случится по нажатию: [unpinLabel] у закреплённого, [pinLabel] у незакреплённого.
 * Описание стоит на самой кнопке, а не на иконке: контур при закреплении становится прозрачным (alpha 0), а такой
 * узел Android исключает из дерева доступности, и описание пропало бы для TalkBack и UiAutomator.
 *
 * При закреплении иконка подпрыгивает и контур перетекает в заливку, при откреплении наклоняется и возвращается.
 * Анимация только после действия пользователя, см. [PinToggleState].
 */
@Composable
fun PinToggleButton(
    pinned: Boolean,
    onToggle: () -> Unit,
    pinLabel: String,
    unpinLabel: String,
    modifier: Modifier = Modifier,
    state: PinToggleState = LocalPinToggleState.current ?: rememberPinToggleState(),
) {
    val scale = remember { Animatable(1f) }
    val rotation = remember { Animatable(0f) }
    // Доля заливки: 0 — контур, 1 — закреплённая иконка.
    val fill = remember { Animatable(if (pinned) 1f else 0f) }
    val firstRun = remember { booleanArrayOf(true) }
    // Взвод живёт недолго: нажатие, которое ничего не изменило, не должно оживить чужую смену позже.
    LaunchedEffect(state.token) {
        if (state.expected != null) {
            val start = withFrameNanos { it }
            var now = start
            while (now - start < ArmTimeoutNanos) now = withFrameNanos { it }
            state.disarm()
        }
    }
    LaunchedEffect(pinned) {
        // Прерванная анимация не должна оставить иконку повёрнутой или раздутой.
        scale.snapTo(1f)
        rotation.snapTo(0f)
        val target = if (pinned) 1f else 0f
        val enter = firstRun[0]
        firstRun[0] = false
        val animate = !enter && state.expected == pinned && coroutineContext[MotionDurationScale]?.scaleFactor != 0f
        state.disarm()
        if (!animate) {
            fill.snapTo(target)
            return@LaunchedEffect
        }
        launch { fill.animateTo(target, spring(stiffness = Spring.StiffnessMedium)) }
        if (pinned) {
            scale.animateTo(PinBounceScale, PinKickSpec)
            scale.animateTo(1f, PinSettleSpec)
        } else {
            rotation.animateTo(UnpinTiltDegrees, PinKickSpec)
            rotation.animateTo(0f, PinSettleSpec)
        }
    }
    IconToggleButton(
        checked = pinned,
        onCheckedChange = {
            state.arm(expectedPinned = !pinned)
            onToggle()
        },
        modifier = modifier.semantics {
            pinScale = { scale.value }
            pinRotation = { rotation.value }
            pinFill = { fill.value }
            contentDescription = if (pinned) unpinLabel else pinLabel
        },
    ) {
        val outline = MaterialTheme.colorScheme.onSurfaceVariant
        val filled = MaterialTheme.colorScheme.primary
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
            },
        ) {
            // Контур и заливка лежат друг на друге, прозрачность читается в фазе отрисовки.
            Icon(
                painter = painterResource(R.drawable.ic_pin),
                contentDescription = null,
                modifier = Modifier.graphicsLayer { alpha = 1f - fill.value },
                tint = outline,
            )
            Icon(
                painter = painterResource(R.drawable.ic_pin_filled),
                contentDescription = null,
                modifier = Modifier.graphicsLayer { alpha = fill.value },
                tint = filled,
            )
        }
    }
}

@Preview
@Composable
private fun PinToggleButtonPinnedPreview() {
    BlStatsTheme(palette = SaberPalette) {
        PinToggleButton(pinned = true, onToggle = {}, pinLabel = "Pin", unpinLabel = "Unpin")
    }
}

@Preview
@Composable
private fun PinToggleButtonUnpinnedPreview() {
    BlStatsTheme(palette = SaberPalette) {
        PinToggleButton(pinned = false, onToggle = {}, pinLabel = "Pin", unpinLabel = "Unpin")
    }
}
