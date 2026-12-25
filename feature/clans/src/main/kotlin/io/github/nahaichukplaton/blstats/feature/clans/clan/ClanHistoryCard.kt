package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Constraints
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
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.vicoTheme
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.feature.clans.R
import kotlin.math.roundToInt
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Теги графика и подписи его оси Y для тестов. */
internal const val ClanHistoryChartTag = "clan-history-chart"
internal const val ClanHistoryAxisTag = "clan-history-axis"

private val ChartHeight = 200.dp
private val CardPadding = 16.dp
private val TitleRowMinHeight = 48.dp
private val TitleRowPadding = 12.dp
private val ArrowSize = 24.dp
private const val HalfTurn = 180f

/**
 * История клана: число захваченных карт или PP по дням. График того же вида, что в профиле игрока, но проще: ось X
 * идёт по датам, линия появляется сразу. [points] — не меньше [MinHistoryPoints]. Пока карточка не [expanded], графика
 * нет вовсе.
 */
@Composable
internal fun ClanHistoryCard(
    points: List<ClanChartPoint>,
    mode: ClanHistoryMode,
    expanded: Boolean,
    onEvent: (ClanEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    HistoryCardFrame(mode = mode, expanded = expanded, onEvent = onEvent, modifier = modifier) { axisTitle ->
        HistoryChart(points = points, mode = mode, axisTitle = axisTitle)
    }
}

/**
 * Заглушка на месте [ClanHistoryCard], пока история грузится. Размер ей даёт невидимая карточка без графика в том же
 * состоянии [expanded], поэтому список под ней не сдвигается, когда история приходит.
 */
@Composable
internal fun ClanHistoryPlaceholder(expanded: Boolean, modifier: Modifier = Modifier) {
    SizedPlaceholder(shimmer = rememberShimmer(), modifier = modifier) {
        HistoryCardFrame(mode = ClanHistoryMode.Captured, expanded = expanded, onEvent = {}) {
            Spacer(modifier = Modifier.fillMaxWidth().height(ChartHeight))
        }
    }
}

/**
 * Карточка, общая для готовой и заглушки. Свёрнутая — одна строка [HistoryHeader], раскрытая — ещё переключатель в
 * этой строке, под ней подпись оси Y и [chart]; он получает эту подпись для своего описания.
 */
@Composable
private fun HistoryCardFrame(
    mode: ClanHistoryMode,
    expanded: Boolean,
    onEvent: (ClanEvent) -> Unit,
    modifier: Modifier = Modifier,
    chart: @Composable (axisTitle: String) -> Unit,
) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        HistoryHeader(expanded = expanded, mode = mode, onEvent = onEvent)
        // Без анимации размера, как описание клана.
        if (!expanded) return@BlStatsCard
        Column(
            modifier = Modifier.padding(start = CardPadding, end = CardPadding, bottom = CardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val axisTitle = stringResource(mode.axisTitle)
            // TalkBack подпись оси Y пропускает: те же слова начинают описание графика.
            Text(
                text = axisTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics { testTag = ClanHistoryAxisTag },
            )
            chart(axisTitle)
        }
    }
}

private val ClanHistoryMode.axisTitle: Int
    @StringRes get() = when (this) {
        ClanHistoryMode.Captured -> R.string.clan_history_axis_captured
        ClanHistoryMode.Pp -> R.string.clan_history_axis_pp
    }

/**
 * Строка заголовка и, если карточка [expanded], переключатель в ней же, слева от стрелки. Когда места в строке мало
 * (узкий экран, крупный шрифт), переключатель встаёт под неё. Раскладка та же, что у карточки истории в профиле.
 *
 * Переключатель лежит поверх строки, а не внутри: иначе его семантика слилась бы с кнопкой заголовка.
 */
@Composable
private fun HistoryHeader(expanded: Boolean, mode: ClanHistoryMode, onEvent: (ClanEvent) -> Unit) {
    val inset = BlStatsTheme.shapes.cardContentInset
    Layout(
        content = {
            HistoryTitleRow(expanded = expanded, onClick = { onEvent(ClanEvent.HistoryExpandedChanged(!expanded)) })
            if (expanded) {
                HistoryModeSwitch(mode = mode, onModeSelected = { onEvent(ClanEvent.HistoryModeSelected(it)) })
            }
        },
    ) { measurables, constraints ->
        // Забираем боковой отступ, который `BlStatsCard` положил вокруг содержимого, чтобы нажимались и края строки.
        val side = inset.roundToPx()
        val rowWidth = constraints.maxWidth + side * 2
        val padding = CardPadding.roundToPx()
        val gap = TitleRowPadding.roundToPx()
        val title = measurables.first()
        val switch = measurables.getOrNull(1)?.measure(Constraints())
        val switchWidth = switch?.width ?: 0
        val switchHeight = switch?.height ?: 0
        val fits = title.maxIntrinsicWidth(Constraints.Infinity) + switchWidth + gap * 2 <= rowWidth
        val row = title.measure(
            Constraints(
                minWidth = rowWidth,
                maxWidth = rowWidth,
                minHeight = if (switch != null && fits) switchHeight + gap * 2 else 0,
            ),
        )
        // На экране 320 dp при шрифте 2 «Captured» у капсулы не помещается и в свою строку: слово разорвалось бы.
        // Уменьшаем переключатель целиком.
        val ownRowWidth = constraints.maxWidth - padding * 2
        val scale = if (switchWidth > ownRowWidth) ownRowWidth.toFloat() / switchWidth else 1f
        val ownRowHeight = (switchHeight * scale).roundToInt()
        val height = if (switch == null || fits) row.height else row.height + ownRowHeight + gap
        layout(constraints.maxWidth, height) {
            row.placeRelative(-side, 0)
            val end = constraints.maxWidth - padding
            if (fits) {
                val x = end - switchWidth - ArrowSize.roundToPx() - gap
                switch?.placeRelative(x, (row.height - switchHeight) / 2)
            } else {
                // Слой уменьшает к середине, поэтому совмещаем середины.
                val x = end - ((switchWidth * scale).roundToInt() + switchWidth) / 2
                switch?.placeRelativeWithLayer(x, row.height + (ownRowHeight - switchHeight) / 2) {
                    scaleX = scale
                    scaleY = scale
                }
            }
        }
    }
}

@Composable
private fun HistoryModeSwitch(mode: ClanHistoryMode, onModeSelected: (ClanHistoryMode) -> Unit) {
    BlStatsSegmentedSwitch(
        options = ClanHistoryMode.entries,
        selected = mode,
        label = {
            stringResource(
                when (it) {
                    ClanHistoryMode.Captured -> R.string.clan_history_captured
                    ClanHistoryMode.Pp -> R.string.clan_history_pp
                },
            )
        },
        onSelect = onModeSelected,
    )
}

/** Заголовок во всю ширину карточки: нажатие раскрывает и сворачивает её. Рябь обрезает форма карточки. */
@Composable
private fun HistoryTitleRow(expanded: Boolean, onClick: () -> Unit) {
    val inset = BlStatsTheme.shapes.cardContentInset
    val state = stringResource(if (expanded) R.string.clan_history_expanded else R.string.clan_history_collapsed)
    Row(
        modifier = Modifier
            .clickable(
                onClickLabel = stringResource(if (expanded) R.string.clan_history_hide else R.string.clan_history_show),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                heading()
                stateDescription = state
            }
            .heightIn(min = TitleRowMinHeight)
            .padding(horizontal = inset + CardPadding, vertical = TitleRowPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.clan_history_title), style = MaterialTheme.typography.titleMedium)
        Icon(
            painter = painterResource(DsR.drawable.ds_ic_arrow_drop_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ArrowSize).rotate(if (expanded) HalfTurn else 0f),
        )
    }
}

@Composable
private fun HistoryChart(points: List<ClanChartPoint>, mode: ClanHistoryMode, axisTitle: String) {
    val locale = currentLocale()
    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(points, mode) {
        modelProducer.runTransaction {
            lineModel { series(x = points.map { it.day }, y = points.map { it.point.chartValue(mode) }) }
        }
    }
    val axis = remember(points, mode) {
        val values = points.map { it.point.chartValue(mode) }
        chartAxis(values.min(), values.max())
    }
    val rangeProvider = remember(axis) { CartesianLayerRangeProvider.fixed(minY = axis.min, maxY = axis.max) }
    val itemPlacer = remember(axis) { VerticalAxis.ItemPlacer.step({ axis.step }, shiftTopLines = false) }
    val valueFormatter = remember(locale) {
        CartesianValueFormatter { _, value, _ -> formatCount(value.roundToInt(), locale) }
    }
    val dateFormatter = remember(points, locale) {
        CartesianValueFormatter { _, day, _ -> points.dateLabel(day.roundToInt(), locale) }
    }
    val axisLabel = rememberAxisLabelComponent(
        style = MaterialTheme.typography.labelSmall
            .copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            .tabularNumbers(),
    )
    val gridLine = rememberAxisGuidelineComponent(
        fill = Fill(MaterialTheme.colorScheme.outlineVariant),
        shape = RectangleShape,
    )
    // Линию TalkBack прочитать не может, поэтому называем, что на графике и как изменилось значение.
    val description = stringResource(
        R.string.clan_history_description,
        axisTitle,
        formatCount(points.first().point.chartValue(mode).roundToInt(), locale),
        formatCount(points.last().point.chartValue(mode).roundToInt(), locale),
    )
    ProvideVicoTheme(rememberM3VicoTheme()) {
        val line = LineCartesianLayer.rememberLine(
            LineCartesianLayer.LineFill.single(Fill(vicoTheme.lineCartesianLayerColors.first())),
        )
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(line),
                    rangeProvider = rangeProvider,
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    valueFormatter = valueFormatter,
                    guideline = gridLine,
                    itemPlacer = itemPlacer,
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = dateFormatter,
                    guideline = null,
                ),
            ),
            modelProducer = modelProducer,
            animationSpec = null,
            initialAnimationSpec = null,
            // Вся история помещается в ширину карточки: без прокрутки и масштабирования.
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                .clearAndSetSemantics {
                    contentDescription = description
                    testTag = ClanHistoryChartTag
                },
        )
    }
}
