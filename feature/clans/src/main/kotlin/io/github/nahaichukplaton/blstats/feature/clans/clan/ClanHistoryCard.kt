package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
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
private val TitleRowMinHeight = 48.dp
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
 * Карточка, общая для готовой и заглушки. Свёрнутая — одна строка [HistoryTitleRow], раскрытая — ещё подпись оси Y,
 * переключатель и [chart]; он получает эту подпись для своего описания.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryCardFrame(
    mode: ClanHistoryMode,
    expanded: Boolean,
    onEvent: (ClanEvent) -> Unit,
    modifier: Modifier = Modifier,
    chart: @Composable (axisTitle: String) -> Unit,
) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        HistoryTitleRow(expanded = expanded, onClick = { onEvent(ClanEvent.HistoryExpandedChanged(!expanded)) })
        // Без анимации размера, как описание клана.
        if (!expanded) return@BlStatsCard
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val axisTitle = stringResource(mode.axisTitle)
            // На крупном шрифте переключатель уходит под подпись оси целиком.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                AxisTitle(mode)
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
                    onSelect = { onEvent(ClanEvent.HistoryModeSelected(it)) },
                )
            }
            chart(axisTitle)
        }
    }
}

/**
 * Подпись оси Y. Место занимают обе подписи, видна одна: иначе в одном режиме переключатель переносился бы, а в другом
 * нет, и высота карточки менялась бы. TalkBack подпись пропускает: те же слова начинают описание графика.
 */
@Composable
private fun AxisTitle(mode: ClanHistoryMode) {
    Box(modifier = Modifier.clearAndSetSemantics { testTag = ClanHistoryAxisTag }) {
        ClanHistoryMode.entries.forEach { option ->
            Text(
                text = stringResource(option.axisTitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alpha(if (option == mode) 1f else 0f),
            )
        }
    }
}

private val ClanHistoryMode.axisTitle: Int
    @StringRes get() = when (this) {
        ClanHistoryMode.Captured -> R.string.clan_history_axis_captured
        ClanHistoryMode.Pp -> R.string.clan_history_axis_pp
    }

/** Заголовок во всю ширину карточки: нажатие раскрывает и сворачивает её. Рябь обрезает форма карточки. */
@Composable
private fun HistoryTitleRow(expanded: Boolean, onClick: () -> Unit) {
    val inset = BlStatsTheme.shapes.cardContentInset
    val state = stringResource(if (expanded) R.string.clan_history_expanded else R.string.clan_history_collapsed)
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
                onClickLabel = stringResource(if (expanded) R.string.clan_history_hide else R.string.clan_history_show),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                heading()
                stateDescription = state
            }
            .heightIn(min = TitleRowMinHeight)
            .padding(horizontal = inset + 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(R.string.clan_history_title), style = MaterialTheme.typography.titleMedium)
        Icon(
            painter = painterResource(DsR.drawable.ds_ic_arrow_drop_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (expanded) HalfTurn else 0f),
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
    val dateFormatter = remember(points) {
        CartesianValueFormatter { _, day, _ -> points.dateLabel(day.roundToInt()) }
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
