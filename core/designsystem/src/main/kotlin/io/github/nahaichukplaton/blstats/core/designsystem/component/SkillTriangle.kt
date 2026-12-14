package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

private const val RevealMillis = 600
private const val FillAlpha = 0.35f
private val StrokeWidth = 2.dp
private val ReferenceStrokeWidth = 1.dp
private val ReferenceDash = 4.dp
private val LabelGap = 2.dp

/** Выше этого масштаба шрифта подписи вершин не растут. */
internal const val MaxLabelFontScale = 1.15f
private const val MaxLabelPadFraction = 0.25f

/**
 * Треугольник навыков игрока: PP точности (Acc), техники (Tech) и прохождения (Pass), как на сайте BeatLeader.
 * Пунктиром рисуется опорный треугольник (все оси заполнены), сплошной заливкой — игрок.
 * Числа не рисуются: их читает TalkBack из [contentDescription].
 *
 * Скрывай треугольник, если [SkillValues.hasSkills] ложно. При первом показе вершины вырастают из центра; сохранённое
 * состояние не даёт проиграть рост заново при повороте экрана.
 *
 * @param scale общий масштаб двух игроков в сравнении ([sharedSkillScale]); `null` — собственный масштаб.
 * @param showLabels подписи Acc, Tech и Pass у вершин; для них оставляются поля по размеру текста.
 * @param contentDescription описание для TalkBack; `null` — не вешать (описание ставит вызывающий).
 * @param contentModifier применяется к самому рисунку, внутри узла с описанием: например, появление через прозрачность.
 * Так описание не пропадает из дерева доступности вместе с прозрачностью рисунка.
 */
@Composable
fun SkillTriangle(
    acc: Double,
    tech: Double,
    pass: Double,
    modifier: Modifier = Modifier,
    scale: Double? = null,
    showLabels: Boolean = false,
    contentDescription: String? = skillTriangleDescription(acc, tech, pass),
    contentModifier: Modifier = Modifier,
) {
    val skills = SkillValues(acc = acc, tech = tech, pass = pass)
    val progress = rememberSkillReveal()
    val accent = BlStatsTheme.palette
    val fill = Brush.linearGradient(
        listOf(accent.accentStart.copy(alpha = FillAlpha), accent.accentEnd.copy(alpha = FillAlpha)),
    )
    val stroke = Brush.linearGradient(listOf(accent.accentStart, accent.accentEnd))
    val referenceColor = MaterialTheme.colorScheme.outline
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val density = LocalDensity.current
    val techText = stringResource(R.string.ds_skill_tech)
    val accText = stringResource(R.string.ds_skill_acc)
    val passText = stringResource(R.string.ds_skill_pass)
    val labels = if (showLabels) {
        measureSkillLabels(measurer, listOf(techText, accText, passText), labelStyle, density)
    } else {
        null
    }
    val describing = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    } else {
        Modifier
    }
    Box(modifier = modifier.then(describing)) {
        Canvas(modifier = contentModifier.fillMaxSize()) {
            val frame = skillTriangleFrame(size.width, size.height, labels, if (labels != null) LabelGap.toPx() else 0f)
            fun point(p: Offset) = frame.origin + p * frame.side
            val reference = Path().apply {
                moveTo(point(SkillTechVertex))
                lineTo(point(SkillAccVertex))
                lineTo(point(SkillPassVertex))
                close()
            }
            drawPath(
                path = reference,
                color = referenceColor,
                style = Stroke(
                    width = ReferenceStrokeWidth.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(ReferenceDash.toPx(), ReferenceDash.toPx())),
                ),
            )
            // Прогресс читается здесь, в фазе отрисовки: кадры роста не перекомпонуют треугольник.
            val v = skillVertices(skills, scale, progress.value)
            val player = Path().apply {
                moveTo(point(v.tech))
                lineTo(point(v.acc))
                lineTo(point(v.pass))
                close()
            }
            drawPath(player, brush = fill)
            drawPath(player, brush = stroke, style = Stroke(width = StrokeWidth.toPx(), join = StrokeJoin.Round))
            if (labels != null) drawLabels(labels, frame)
        }
    }
}

/** Описание для TalkBack: «Skill triangle: Acc 7,117 pp, Tech 901 pp, Pass 934 pp». */
@Composable
fun skillTriangleDescription(acc: Double, tech: Double, pass: Double): String {
    val locale = currentLocale()
    return stringResource(
        R.string.ds_skill_triangle_description,
        formatCount(acc.finiteOrZero().roundToInt(), locale),
        formatCount(tech.finiteOrZero().roundToInt(), locale),
        formatCount(pass.finiteOrZero().roundToInt(), locale),
    )
}

/** Положение единичного треугольника на холсте: левый верхний угол его рамки и длина стороны. */
internal class TriangleFrame(val origin: Offset, val side: Float)

/**
 * Подписи вершин меряются при масштабе шрифта не выше [MaxLabelFontScale]: холст фиксированного размера,
 * а подписи в sp иначе съедали бы треугольник при крупном шрифте системы.
 */
internal fun measureSkillLabels(
    measurer: TextMeasurer,
    texts: List<String>,
    style: TextStyle,
    density: Density,
): List<TextLayoutResult> {
    val capped = Density(density.density, minOf(density.fontScale, MaxLabelFontScale))
    return texts.map { measurer.measure(it, style, density = capped) }
}

/**
 * Рамка единичного треугольника на холсте [width] x [height] (px). Подписи стоят над верхними вершинами и под нижней
 * по центру вершины: слева и справа нужна половина их ширины, сверху и снизу высота плюс [gap].
 */
internal fun skillTriangleFrame(
    width: Float,
    height: Float,
    labels: List<TextLayoutResult>?,
    gap: Float,
): TriangleFrame {
    val labelHeight = labels?.maxOf { it.size.height }?.toFloat() ?: 0f
    // Поля ограничены долей холста: даже при странных метриках шрифта треугольник не выжимается в ноль.
    val padX = ((labels?.maxOf { it.size.width } ?: 0) / 2f).coerceAtMost(width * MaxLabelPadFraction)
    val padY = (if (labels != null) labelHeight + gap else 0f).coerceAtMost(height * MaxLabelPadFraction)
    val side = minOf(width - 2 * padX, (height - 2 * padY) / SkillTriangleHeight).coerceAtLeast(0f)
    val left = (width - side) / 2
    val top = (height - side * SkillTriangleHeight) / 2
    return TriangleFrame(Offset(left, top), side)
}

private fun DrawScope.drawLabels(labels: List<TextLayoutResult>, frame: TriangleFrame) {
    val gap = LabelGap.toPx()
    val (tech, acc, pass) = labels
    fun centred(layout: TextLayoutResult, vertex: Offset, above: Boolean) {
        val centre = frame.origin + vertex * frame.side
        val x = centre.x - layout.size.width / 2f
        val y = if (above) centre.y - gap - layout.size.height else centre.y + gap
        drawText(layout, topLeft = Offset(x, y))
    }
    centred(tech, SkillTechVertex, above = true)
    centred(acc, SkillAccVertex, above = true)
    centred(pass, SkillPassVertex, above = false)
}

private fun Path.moveTo(p: Offset) = moveTo(p.x, p.y)

private fun Path.lineTo(p: Offset) = lineTo(p.x, p.y)

/**
 * Ход роста треугольника из центра. «Уже показан» хранится в `rememberSaveable`: поворот экрана и возврат к
 * элементу списка не проигрывают рост заново. Отмечается при старте, чтобы поворот посреди роста тоже не повторял его.
 */
@Composable
private fun rememberSkillReveal(): Animatable<Float, *> {
    var revealed by rememberSaveable { mutableStateOf(false) }
    // Начальное значение читается мимо наблюдения: когда эффект ставит revealed, SkillTriangle не пересобирается.
    val progress = remember { Animatable(if (Snapshot.withoutReadObservation { revealed }) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (revealed) return@LaunchedEffect
        revealed = true
        // Масштаб анимаций 0 (анимации выключены): сразу конечное состояние.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(1f, tween(RevealMillis, easing = FastOutSlowInEasing))
        }
    }
    return progress
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SkillTrianglePreview() {
    BlStatsTheme {
        SkillTriangle(
            acc = 7116.78,
            tech = 901.18,
            pass = 934.32,
            modifier = Modifier.size(100.dp),
            showLabels = true,
        )
    }
}
