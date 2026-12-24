package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Минимум точек, с которого график имеет смысл. */
private const val MIN_CHART_POINTS = 2

private val CardPadding = 12.dp
private val TitleRowMinHeight = 48.dp
private const val HalfTurn = 180f

/** Подпись даты на оси X; `DateTimeFormatter` неизменяем и потокобезопасен, один на все графики. */
private val ChartDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM").withZone(ZoneOffset.UTC)

/**
 * История ранга и PP. Свёрнутая карточка — одна строка [HistoryTitleRow], раскрытая — ещё переключатель и график
 * или текст, что точек пока мало.
 */
@Composable
internal fun HistoryCard(
    history: List<RankHistoryPoint>,
    mode: ChartMode,
    expanded: Boolean,
    locale: Locale,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier,
    drawProbe: RevealDrawProbe? = null,
) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        HistoryTitleRow(expanded = expanded, onClick = { onEvent(ProfileEvent.HistoryExpandedChanged(!expanded)) })
        // Без анимации размера, как карточка истории клана.
        if (expanded) {
            HistoryDetails(
                history = history,
                mode = mode,
                locale = locale,
                onModeSelected = { onEvent(ProfileEvent.ChartModeSelected(it)) },
                drawProbe = drawProbe,
            )
        }
    }
}

/** Заголовок во всю ширину карточки: нажатие раскрывает и сворачивает её. Рябь обрезает форма карточки. */
@Composable
private fun HistoryTitleRow(expanded: Boolean, onClick: () -> Unit) {
    val inset = BlStatsTheme.shapes.cardContentInset
    val state = stringResource(if (expanded) R.string.profile_chart_expanded else R.string.profile_chart_collapsed)
    Row(
        modifier = Modifier
            .layout { measurable, constraints ->
                // Забираем боковой отступ, который `BlStatsCard` положил вокруг содержимого, чтобы нажимались и края.
                val extra = (inset * 2).roundToPx()
                val width = constraints.maxWidth + extra
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .clickable(
                onClickLabel = stringResource(
                    if (expanded) R.string.profile_chart_hide else R.string.profile_chart_show,
                ),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                heading()
                stateDescription = state
            }
            .heightIn(min = TitleRowMinHeight)
            .padding(horizontal = inset + CardPadding, vertical = CardPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.profile_chart_title), style = MaterialTheme.typography.titleMedium)
        Icon(
            painter = painterResource(DsR.drawable.ds_ic_arrow_drop_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (expanded) HalfTurn else 0f),
        )
    }
}

@Composable
private fun HistoryDetails(
    history: List<RankHistoryPoint>,
    mode: ChartMode,
    locale: Locale,
    onModeSelected: (ChartMode) -> Unit,
    drawProbe: RevealDrawProbe?,
) {
    // Прогресс и признак видимости живут здесь: выше графика, чтобы сыгранный режим пережил его уход из композиции
    // (в режиме слишком мало точек), но внутри раскрытой части, чтобы линия прорисовывалась при каждом раскрытии.
    var chartVisible by remember { mutableStateOf(false) }
    val reveal = rememberHistoryReveal(mode, chartVisible)
    Column(
        modifier = Modifier.padding(start = CardPadding, end = CardPadding, bottom = CardPadding),
        verticalArrangement = Arrangement.spacedBy(CardPadding),
    ) {
        ChartModeSwitch(mode = mode, onModeSelected = onModeSelected, modifier = Modifier.align(Alignment.End))
        val points = remember(history, mode) { history.chartPoints(mode) }
        if (points.size >= MIN_CHART_POINTS) {
            HistoryChart(
                points = points,
                mode = mode,
                locale = locale,
                reveal = reveal,
                onVisibleChange = { chartVisible = it },
                drawProbe = drawProbe,
            )
        } else {
            Text(
                text = stringResource(R.string.profile_chart_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChartModeSwitch(mode: ChartMode, onModeSelected: (ChartMode) -> Unit, modifier: Modifier = Modifier) {
    BlStatsSegmentedSwitch(
        options = ChartMode.entries,
        selected = mode,
        label = {
            stringResource(
                when (it) {
                    ChartMode.Rank -> R.string.profile_chart_rank
                    ChartMode.Pp -> R.string.profile_chart_pp
                },
            )
        },
        onSelect = onModeSelected,
        modifier = modifier,
    )
}

/**
 * Значения по оси Y. Ранг откладывается со знаком минус, чтобы «лучше» было выше;
 * подписи оси показывают его без знака.
 */
internal fun RankHistoryPoint.chartValue(mode: ChartMode): Double = when (mode) {
    ChartMode.Rank -> -rank.toDouble()
    ChartMode.Pp -> pp
}

/**
 * Точки для графика. Пока у игрока нет ранга, API отдаёт `rank = 0` — такие дни на графике ранга
 * пропускаются, иначе они выглядели бы как первое место. Нулевой PP — настоящее значение.
 */
internal fun List<RankHistoryPoint>.chartPoints(mode: ChartMode): List<RankHistoryPoint> = when (mode) {
    ChartMode.Rank -> filter { it.rank > 0 }
    ChartMode.Pp -> this
}

/** Значение точки так, как оно подписано на оси: ранг с решёткой, PP целым числом. */
internal fun RankHistoryPoint.chartLabel(mode: ChartMode, locale: Locale): String = when (mode) {
    ChartMode.Rank -> ProfileFormat.rank(rank, locale)
    ChartMode.Pp -> formatCount(pp.roundToInt(), locale)
}

@Composable
private fun HistoryChart(
    points: List<RankHistoryPoint>,
    mode: ChartMode,
    locale: Locale,
    reveal: Animatable<Float, AnimationVector1D>,
    onVisibleChange: (Boolean) -> Unit,
    drawProbe: RevealDrawProbe?,
    modifier: Modifier = Modifier,
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    DisposableEffect(Unit) {
        onDispose { onVisibleChange(false) }
    }
    LaunchedEffect(points, mode) {
        modelProducer.runTransaction {
            lineModel { series(x = points.indices.toList(), y = points.map { it.chartValue(mode) }) }
        }
    }

    // По умолчанию ось Y начинается с нуля, и линия ранга ~9000 выглядела бы плоской. Границы прижаты к кратным
    // шагу, а ItemPlacer ставит деления с тем же шагом: подписи выходят круглыми, а не «#6 892, #9 892».
    val yAxis = remember(points, mode) {
        val values = points.map { it.chartValue(mode) }
        val bounds = axisBounds(values.min(), values.max())
        YAxisSpec(bounds = bounds, step = niceStep(bounds.endInclusive - bounds.start))
    }
    val rangeProvider = remember(yAxis) {
        CartesianLayerRangeProvider.fixed(minY = yAxis.bounds.start, maxY = yAxis.bounds.endInclusive)
    }
    val itemPlacer = remember(yAxis) { VerticalAxis.ItemPlacer.step({ yAxis.step }, shiftTopLines = false) }
    val axisLabel = rememberAxisLabelComponent(
        style = MaterialTheme.typography.labelSmall
            .copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            .tabularNumbers(),
    )
    val gridLine = rememberAxisGuidelineComponent(
        fill = Fill(MaterialTheme.colorScheme.outlineVariant),
        shape = RectangleShape,
    )
    val valueFormatter = remember(mode, locale) {
        CartesianValueFormatter { _, value, _ ->
            when (mode) {
                ChartMode.Rank -> ProfileFormat.rank(abs(value).roundToInt(), locale)
                ChartMode.Pp -> formatCount(value.roundToInt(), locale)
            }
        }
    }
    // Линию графика TalkBack прочитать не может, поэтому называем, что на нём и как изменилось значение.
    val description = stringResource(
        R.string.profile_chart_description,
        stringResource(
            when (mode) {
                ChartMode.Rank -> R.string.profile_chart_rank
                ChartMode.Pp -> R.string.profile_chart_pp
            },
        ),
        points.first().chartLabel(mode, locale),
        points.last().chartLabel(mode, locale),
    )
    val dateFormatter = remember(points) {
        // Форматтер Vico не должен возвращать пустую строку.
        CartesianValueFormatter { _, x, _ ->
            points.getOrNull(x.roundToInt())?.let { ChartDateFormatter.format(it.timestamp) } ?: " "
        }
    }

    ProvideVicoTheme(rememberM3VicoTheme()) {
        // Линия открывается слева направо; прогресс читается в фазе отрисовки.
        val revealLayer = rememberRevealLineLayer(rangeProvider, drawProbe) { reveal.value }
        CartesianChartHost(
            chart = rememberCartesianChart(
                revealLayer,
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    valueFormatter = valueFormatter,
                    guideline = gridLine,
                    itemPlacer = itemPlacer,
                ),
                // Вертикальной сетки нет: только горизонтальные линии от оси Y.
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = dateFormatter,
                    guideline = null,
                ),
            ),
            modelProducer = modelProducer,
            // Свою анимацию смены модели Vico отключаем: она наложилась бы на прорисовку линии.
            animationSpec = null,
            initialAnimationSpec = null,
            // Вся история помещается в ширину карточки: без прокрутки и масштабирования.
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            modifier = modifier
                .fillMaxWidth()
                .height(220.dp)
                .onVisibilityChanged(minFractionVisible = HISTORY_REVEAL_MIN_VISIBLE, callback = onVisibleChange)
                .clearAndSetSemantics {
                    contentDescription = description
                    testTag = HISTORY_CHART_TAG
                },
        )
    }
}

private class YAxisSpec(val bounds: ClosedFloatingPointRange<Double>, val step: Double)

/** Делений на оси Y не больше стольки. */
private const val TARGET_TICKS = 5

private const val STEP_EPSILON = 1e-9

private const val DECADE = 10.0

private val STEP_MULTIPLIERS = doubleArrayOf(1.0, 2.0, 5.0)

/** Шаг 1, 2 или 5 x 10^k, при котором на [range] приходится не больше [TARGET_TICKS] делений. */
internal fun niceStep(range: Double): Double {
    if (range <= 0.0) return 1.0
    var magnitude = 10.0.pow(floor(log10(range / TARGET_TICKS)) - 1)
    while (true) {
        for (multiplier in STEP_MULTIPLIERS) {
            val step = multiplier * magnitude
            if (range / step <= TARGET_TICKS + STEP_EPSILON) return step
        }
        magnitude *= DECADE
    }
}

/** Границы оси Y: минимум округлён вниз, максимум вверх до кратных шагу; ось не вырождается в точку. */
internal fun axisBounds(min: Double, max: Double): ClosedFloatingPointRange<Double> {
    val step = niceStep(max - min)
    val low = floor(min / step + STEP_EPSILON) * step
    var high = ceil(max / step - STEP_EPSILON) * step
    if (high <= low) high = low + step
    return low..high
}
