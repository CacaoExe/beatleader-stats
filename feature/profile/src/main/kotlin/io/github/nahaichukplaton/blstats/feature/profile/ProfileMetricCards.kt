package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillTriangle
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers

/**
 * Главный блок профиля: PP, глобальный ранг и треугольник навыков, каждый показатель читается TalkBack одной фразой.
 * Всё в одной строке (треугольник, PP, ранг), если помещается. Иначе треугольник переносится выше и стоит по
 * центру; если вдвоём PP и ранг не помещаются, ранг уходит ниже PP. Значения не рвутся и не обрезаются.
 *
 * @param skills PP по осям; `null` или все нули — треугольника нет.
 */
@Composable
internal fun ProfileHero(metrics: List<Metric>, modifier: Modifier = Modifier, skills: SkillValues? = null) {
    require(metrics.size == HeroMetricCount) { "ProfileHero shows PP and rank, got ${metrics.size} metrics" }
    val visibleSkills = skills?.takeIf { it.hasSkills }
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp)) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val labels = metrics.map { stringResource(it.label) }
            val changes = metrics.map { metric ->
                metric.change?.let { stringResource(R.string.profile_week_change, it.text) }
            }
            val styles = HeroStyles(
                value = MaterialTheme.typography.headlineLarge.tabularNumbers(),
                label = MaterialTheme.typography.labelMedium,
                change = MaterialTheme.typography.labelSmall.tabularNumbers(),
            )
            val available = with(density) { maxWidth.roundToPx() }
            // Замер текста не повторяется при каждой перекомпоновке: пересчёт только при смене входов.
            val valueScale = remember(visibleSkills != null, metrics, labels, changes, styles, available, density) {
                if (visibleSkills == null) {
                    1f
                } else {
                    val texts = metrics.indices.map { HeroTexts(labels[it], metrics[it].value, changes[it]) }
                    fittingValueScale(measurer, density, texts, styles, available)
                }
            }
            HeroLayout(
                modifier = Modifier.fillMaxWidth(),
                metrics = {
                    metrics.forEach { metric -> HeroMetric(metric, valueScale) }
                },
                triangle = visibleSkills?.let { visible ->
                    {
                        SkillTriangle(
                            acc = visible.acc,
                            tech = visible.tech,
                            pass = visible.pass,
                            showLabels = true,
                            modifier = Modifier.size(HeroTriangleWidth, HeroTriangleHeight),
                        )
                    }
                },
            )
        }
    }
}

private data class HeroStyles(val value: TextStyle, val label: TextStyle, val change: TextStyle)

private class HeroTexts(val label: String, val value: String, val change: String?)

private const val HeroMetricCount = 2

/**
 * Первый шаг из [HeroValueScales], при котором колонки и треугольник помещаются в [available] px; если не помещается
 * ни один, 1. Подписи и строки «за неделю» от масштаба не зависят, поэтому меряются один раз, а в переборе шагов
 * меряются только значения.
 */
private fun fittingValueScale(
    measurer: TextMeasurer,
    density: Density,
    texts: List<HeroTexts>,
    styles: HeroStyles,
    available: Int,
): Float {
    fun width(text: String, style: TextStyle) =
        measurer.measure(text = text, style = style, softWrap = false, density = density).size.width
    val fixedColumns = texts.map { text ->
        maxOf(width(text.label, styles.label), text.change?.let { width(it, styles.change) } ?: 0)
    }
    val fixed = with(density) { (HeroColumnGap * 2 + HeroFitSlack + HeroTriangleWidth).roundToPx() }
    return HeroValueScales.firstOrNull { scale ->
        val scaled = styles.value.scaled(scale)
        val columns = texts.indices.sumOf { maxOf(fixedColumns[it], width(texts[it].value, scaled)) }
        columns + fixed <= available
    } ?: 1f
}

private fun TextStyle.scaled(scale: Float): TextStyle =
    if (scale == 1f) this else copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)

/**
 * Шаги уменьшения значений PP и ранга, пока всё не уляжется в одну строку. Минимум 0.7 от 32sp (около 22sp),
 * ниже значения читаются хуже, чем когда треугольник переносится выше. Подходящий шаг выбирается заранее
 * по замеру текста, а не пробной перекомпоновкой.
 */
private val HeroValueScales = listOf(1f, 0.9f, 0.8f, 0.7f)
private val HeroFitSlack = 4.dp

private val HeroTriangleWidth = 100.dp
private val HeroTriangleHeight = 96.dp
private val HeroColumnGap = 12.dp
private val HeroRowGap = 12.dp

@Composable
private fun HeroMetric(metric: Metric, valueScale: Float) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(metric.label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = metric.value,
            style = MaterialTheme.typography.headlineLarge.tabularNumbers().scaled(valueScale),
            softWrap = false,
        )
        metric.change?.let { WeekChange(it, MaterialTheme.typography.labelSmall.tabularNumbers()) }
    }
}

/**
 * Раскладка блока: первые два ребёнка (PP и ранг) в [metrics], необязательный [triangle].
 * Если все три помещаются, они в одной строке, треугольник слева. Иначе треугольник по центру выше; ранг
 * начинается за серединой строки (его сдвигает длинное значение PP), а если вдвоём не помещаются, уходит ниже PP.
 */
@Composable
private fun HeroLayout(
    metrics: @Composable () -> Unit,
    triangle: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            metrics()
            triangle?.invoke()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val columnGap = HeroColumnGap.roundToPx()
        val rowGap = HeroRowGap.roundToPx()
        val loose = Constraints(maxWidth = width)
        val (pp, rank) = measurables.take(2).map { it.measure(loose) }
        val tri = measurables.getOrNull(2)?.measure(loose)
        val numbersWidth = pp.width + columnGap + rank.width
        val numbersFit = numbersWidth <= width
        val oneRow = tri != null && numbersFit && numbersWidth + columnGap + tri.width <= width
        val rankHeight = maxOf(pp.height, rank.height)
        val rankStartsHalfway = maxOf(pp.width + columnGap, minOf((width + columnGap) / 2, width - rank.width))
        if (oneRow) {
            val height = maxOf(rankHeight, tri.height)
            layout(width, height) {
                val numbersTop = (height - rankHeight) / 2
                val ppStart = tri.width + columnGap
                tri.place(0, (height - tri.height) / 2)
                pp.place(ppStart, numbersTop)
                rank.place(ppStart + pp.width + columnGap, numbersTop)
            }
        } else {
            val numbersHeight = if (numbersFit) rankHeight else pp.height + rowGap + rank.height
            val triangleBlock = tri?.let { it.height + rowGap } ?: 0
            val height = triangleBlock + numbersHeight
            layout(width, height) {
                tri?.place((width - tri.width) / 2, 0)
                pp.place(0, triangleBlock)
                if (numbersFit) {
                    rank.place(rankStartsHalfway, triangleBlock)
                } else {
                    rank.place(0, triangleBlock + pp.height + rowGap)
                }
            }
        }
    }
}

/** Остальные показатели одной карточкой: подпись слева, значение справа, без рамок у строк. */
@Composable
internal fun ProfileDetailsCard(metrics: List<Metric>, modifier: Modifier = Modifier) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            metrics.forEach { metric -> DetailRow(metric) }
        }
    }
}

@Composable
private fun DetailRow(metric: Metric) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(metric.label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = metric.value,
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                textAlign = TextAlign.End,
            )
            metric.change?.let { WeekChange(it, MaterialTheme.typography.labelSmall.tabularNumbers()) }
        }
    }
}

@Composable
private fun WeekChange(change: Change, style: TextStyle) {
    val color: Color = when (change.trend) {
        Trend.Up -> BlStatsTheme.extendedColors.positive
        Trend.Down -> MaterialTheme.colorScheme.error
        Trend.Flat -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text = stringResource(R.string.profile_week_change, change.text), style = style, color = color)
}
