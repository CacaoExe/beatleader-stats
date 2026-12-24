package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.vicoTheme
import kotlinx.coroutines.flow.first

/** Длительность прорисовки линии слева направо. */
internal const val HISTORY_REVEAL_MILLIS = 1800

/** Тег графика истории для тестов. */
internal const val HISTORY_CHART_TAG = "history_chart"

/** Доля площади графика в окне, с которой начинается прорисовка. */
internal const val HISTORY_REVEAL_MIN_VISIBLE = 0.5f

/**
 * Открытая часть области слоёв [bounds] при прогрессе [progress]. Vico в RTL зеркалит ось X (слой читает
 * `isLtr`/`layoutDirectionMultiplier` контекста), поэтому при [isLtr] = false линия открывается справа налево.
 * [verticalPadding] расширяет клип сверху и снизу, чтобы штрих линии на крайних значениях не обрезался.
 */
internal fun revealRect(bounds: Rect, progress: Float, isLtr: Boolean, verticalPadding: Float = 0f): Rect {
    val shown = bounds.width * progress.coerceIn(0f, 1f)
    val top = bounds.top - verticalPadding
    val bottom = bounds.bottom + verticalPadding
    return if (isLtr) {
        Rect(bounds.left, top, bounds.left + shown, bottom)
    } else {
        Rect(bounds.right - shown, top, bounds.right, bottom)
    }
}

/**
 * Прогресс прорисовки линии, 0..1. Играет при первом показе, при каждом раскрытии карточки (свёрнутая убирает это
 * состояние из композиции) и при каждой смене [mode], но только когда график заметно виден ([visible]); до этого
 * линия скрыта (0f). Сыгранный режим лежит в `rememberSaveable` и пишется
 * после окончания анимации: поворот экрана во время прорисовки проигрывает её заново, а пересозданная после
 * завершения композиция (возврат на профиль) начинает с 1f. Ключ только режим: обновление данных линию заново
 * не рисует, а уход графика с экрана посреди анимации её не прерывает. При выключенных системных анимациях
 * `animateTo` сразу переходит к 1f. Состояние держит вызывающий выше графика, чтобы оно переживало его уход из
 * композиции (мало точек в режиме).
 */
@Composable
internal fun rememberHistoryReveal(mode: ChartMode, visible: Boolean): Animatable<Float, AnimationVector1D> {
    var playedMode by rememberSaveable { mutableStateOf<String?>(null) }
    val progress = remember { Animatable(if (playedMode == mode.name) 1f else 0f) }
    val currentVisible by rememberUpdatedState(visible)
    LaunchedEffect(mode) {
        if (playedMode == mode.name) {
            // Возврат к сыгранному режиму посреди чужой анимации: показываем линию целиком.
            if (progress.value != 1f) progress.snapTo(1f)
        } else {
            if (progress.value != 0f) progress.snapTo(0f)
            snapshotFlow { currentVisible }.first { it }
            progress.animateTo(1f, tween(HISTORY_REVEAL_MILLIS, easing = FastOutLinearInEasing))
            // Отмена (смена режима, поворот) сюда не доходит: режим считается сыгранным только после конца.
            playedMode = mode.name
        }
    }
    return progress
}

/** Одна отрисовка слоя: область слоёв и клип (null — без клипа). Для тестов. */
internal class RevealDraw(val bounds: Rect, val clip: Rect?)

/** Запись отрисовок [RevealLineCartesianLayer], чтобы тесты видели, что слой рисует и клипует. */
internal class RevealDrawProbe {
    val draws = mutableListOf<RevealDraw>()
}

/** Половина толщины линии с запасом, dp: на столько клип выходит за область слоёв по вертикали. */
private const val CLIP_VERTICAL_PADDING_DP = 4f

/**
 * Линейный слой Vico, который открывает линию слева направо: рисует как обычный [LineCartesianLayer], но под клипом
 * по области слоёв (`layerBounds`), так что оси, подписи и сетка остаются на месте. Это именно подкласс: Vico
 * сверяет конкретный тип слоя и падает на обёртках. [progress] читается при отрисовке, поэтому покадровая анимация
 * не пересобирает композицию.
 */
internal class RevealLineCartesianLayer(
    lineProvider: LineCartesianLayer.LineProvider,
    rangeProvider: CartesianLayerRangeProvider,
    private val probe: RevealDrawProbe? = null,
    private val progress: () -> Float,
) : LineCartesianLayer(lineProvider = lineProvider, rangeProvider = rangeProvider) {
    override fun drawInternal(context: CartesianDrawingContext, model: LineCartesianLayerModel) {
        val value = progress()
        val bounds = context.layerBounds
        if (value >= 1f) {
            probe?.draws?.add(RevealDraw(bounds, null))
            super.drawInternal(context, model)
            return
        }
        val clip = with(context) {
            revealRect(bounds, value, context.isLtr, CLIP_VERTICAL_PADDING_DP.dp.pixels)
        }
        probe?.draws?.add(RevealDraw(bounds, clip))
        val canvas = context.canvas
        canvas.save()
        canvas.clipRect(clip, ClipOp.Intersect)
        try {
            super.drawInternal(context, model)
        } finally {
            canvas.restore()
        }
    }
}

/** Слой линии с прорисовкой; цвет — как у слоя по умолчанию в теме Vico. Вызывать внутри `ProvideVicoTheme`. */
@Composable
internal fun rememberRevealLineLayer(
    rangeProvider: CartesianLayerRangeProvider,
    probe: RevealDrawProbe? = null,
    progress: () -> Float,
): RevealLineCartesianLayer {
    val color = vicoTheme.lineCartesianLayerColors.first()
    val line = LineCartesianLayer.rememberLine(LineCartesianLayer.LineFill.single(Fill(color)))
    // `progress` читается только при отрисовке, поэтому лямбда не входит в ключи.
    val currentProgress by rememberUpdatedState(progress)
    return remember(line, rangeProvider, probe) {
        RevealLineCartesianLayer(LineCartesianLayer.LineProvider.series(line), rangeProvider, probe) {
            currentProgress()
        }
    }
}
