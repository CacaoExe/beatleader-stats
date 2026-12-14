package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ChamferShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.DuskPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import kotlinx.coroutines.delay

private val SegmentMinHeight = 44.dp
private val SegmentVerticalPadding = 12.dp
private const val SegmentFlowMillis = 450
private const val ReleaseHoldMillis = 300L

/**
 * Переключатель в стиле темы: ряд сегментов равной ширины, выбран ровно один. Заливка берётся из
 * палитры, форма сегментов из [BlStatsShapes], как у [BlStatsButton]. Переключатели (Rank/PP, Top/Recent и подобные)
 * рисуются через него, а не через Material `SegmentedButton`.
 *
 * По умолчанию переключатель по ширине равен самой длинной подписи (сегменты равной ширины); чтобы растянуть
 * его, передайте `Modifier.fillMaxWidth()`. Сегменты смыкаются без зазора и без линии на стыке (рамка остаётся только
 * снаружи); у наклонной формы они заходят друг на друга на ширину наклона.
 *
 * Заливка выбранного сегмента идёт от `buttonFillStart` к `buttonFillEnd`, у крайнего справа сегмента (при
 * нескольких) обратно, от `buttonFillEnd` к `buttonFillStart`. В RTL крайний справа сегмент — первый в списке.
 *
 * Повторное нажатие на выбранный сегмент [onSelect] не вызывает. Область нажатия сегмента не меньше 48 dp.
 *
 * @param label подпись сегмента; `@Composable`, чтобы брать `stringResource`
 */
@Composable
fun <T> BlStatsSegmentedSwitch(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BlStatsTheme.palette
    val shapes = BlStatsTheme.shapes
    val selectedIndex = options.indexOf(selected)
    Row(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .height(IntrinsicSize.Min)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(-shapes.segmentOverlap),
    ) {
        options.forEachIndexed { index, option ->
            Segment(
                text = label(option),
                isSelected = option == selected,
                selectedIndex = selectedIndex,
                palette = palette,
                shapes = shapes,
                index = index,
                count = options.size,
                onClick = { if (option != selected) onSelect(option) },
            )
        }
    }
}

/** Состояние нажатия сегмента: [pressed] держится до смены выбора после отпускания, [released] отмечает отпускание. */
private class SegmentPress {
    var pressed by mutableStateOf(false)
    var released by mutableStateOf(false)
    var anchorAtStart = false
    var anchorFor = -1

    fun start() {
        pressed = true
        released = false
    }

    fun reset() {
        pressed = false
        released = false
    }
}

@Composable
private fun rememberSegmentPress(interactionSource: MutableInteractionSource, isSelected: Boolean): SegmentPress {
    val press = remember { SegmentPress() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> press.start()
                // Отпускание держит заливку до смены выбора, чтобы цель не прыгала 1 -> 0 -> 1.
                is PressInteraction.Release -> press.released = true
                is PressInteraction.Cancel -> press.reset()
            }
        }
    }
    LaunchedEffect(press.released, isSelected) {
        if (isSelected) {
            press.reset()
        } else if (press.released) {
            // Выбор не сменился (родитель отклонил): откатываем заливку.
            delay(ReleaseHoldMillis)
            press.reset()
        }
    }
    return press
}

/** Идёт ли заливка сегмента (выбран или нажат). Только для тестов, в доступность не попадает. */
internal val SegmentFillingKey = SemanticsPropertyKey<Boolean>("SegmentFilling")
private var SemanticsPropertyReceiver.segmentFilling by SegmentFillingKey

@Composable
private fun RowScope.Segment(
    text: String,
    isSelected: Boolean,
    selectedIndex: Int,
    palette: BlStatsPalette,
    shapes: BlStatsShapes,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val shape = shapes.segmentShape(index, count)
    val scheme = MaterialTheme.colorScheme
    val anchor = remember { SegmentFillAnchor(selectedIndex) }
    anchor.update(index, selectedIndex)
    val interactionSource = remember { MutableInteractionSource() }
    val press = rememberSegmentPress(interactionSource, isSelected)
    val pressFill = press.pressed && !isSelected
    if (pressFill) {
        // Нажатый сегмент заливается со стороны выбранного, как будет при самом выборе.
        press.anchorAtStart = selectedIndex < index
        press.anchorFor = selectedIndex
    }
    val anchorAtStart = if (press.anchorFor == selectedIndex) press.anchorAtStart else anchor.atStart
    val filling = isSelected || pressFill
    // Начальное значение равно цели: при первой композиции анимации нет. Одна доля ведёт заливку, рамку и текст.
    val fraction = animateFloatAsState(
        targetValue = if (filling) 1f else 0f,
        animationSpec = tween(SegmentFlowMillis, easing = FastOutSlowInEasing),
        label = "segmentFill",
    )
    // Градиент не зеркалится в RTL (он физический), поэтому «последний» считаем по физическому правому краю.
    val atRightEdge = count > 1 && index == if (LocalLayoutDirection.current == LayoutDirection.Rtl) 0 else count - 1
    val fillColors = listOf(palette.buttonFillStart, palette.buttonFillEnd)
    val fillBrush = Brush.horizontalGradient(if (atRightEdge) fillColors.reversed() else fillColors)
    val borderColor = scheme.outlineVariant
    val joinedAtStart = index > 0
    val joinedAtEnd = index < count - 1
    val unselectedText = scheme.onSurface
    val textStyle = MaterialTheme.typography.labelLarge.copy(
        hyphens = Hyphens.Auto,
        fontWeight = FontWeight.Bold,
        fontStyle = FontStyle.Italic,
        textAlign = TextAlign.Center,
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = SegmentMinHeight)
            .clip(shape)
            .drawBehind {
                // Доля читается только здесь, в фазе отрисовки: кадры анимации не перекомпонуют сегмент.
                val span = segmentFillSpan(fraction.value, anchorAtStart)
                val mirrored = layoutDirection == LayoutDirection.Rtl
                val from = if (mirrored) 1f - span.end else span.start
                val to = if (mirrored) 1f - span.start else span.end
                drawSegmentDim(from, to)
                if (to > from) {
                    clipRect(left = size.width * from, right = size.width * to) {
                        drawRect(fillBrush)
                    }
                }
                val alpha = 1f - fraction.value
                if (alpha > 0f) {
                    val color = borderColor.copy(alpha = borderColor.alpha * alpha)
                    drawSegmentBorder(shape, color, joinedAtStart, joinedAtEnd)
                }
            }
            .semantics { segmentFilling = filling }
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = shapes.segmentHorizontalPadding, vertical = SegmentVerticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        // Цвет текста читается в фазе отрисовки через ColorProducer: кадры анимации не перекомпонуют сегмент.
        BasicText(
            text = text,
            style = textStyle,
            color = { lerp(unselectedText, Color.White, fraction.value) },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview
@Composable
private fun BlStatsSegmentedSwitchPreview() {
    SwitchPreviewContent(SaberPalette, SkewedShapes)
}

@Preview
@Composable
private fun BlStatsSegmentedSwitchDuskPreview() {
    SwitchPreviewContent(DuskPalette, RoundedShapes)
}

@Preview
@Composable
private fun BlStatsSegmentedSwitchPillPreview() {
    SwitchPreviewContent(SaberPalette, PillShapes, SegmentCounts)
}

@Preview(fontScale = 2f)
@Composable
private fun BlStatsSegmentedSwitchPillLargeFontPreview() {
    SwitchPreviewContent(SaberPalette, PillShapes)
}

@Preview
@Composable
private fun BlStatsSegmentedSwitchChamferPreview() {
    SwitchPreviewContent(SaberPalette, ChamferShapes, SegmentCounts)
}

private val SegmentCounts = listOf(1, 2, 3)

@Composable
private fun SwitchPreviewContent(
    palette: BlStatsPalette,
    shapes: BlStatsShapes,
    counts: List<Int> = listOf(2),
) {
    BlStatsTheme(palette = palette, shapes = shapes) {
        BlStatsBackground {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                counts.forEach { count ->
                    val options = listOf("Rank", "PP", "Top").take(count)
                    BlStatsSegmentedSwitch(
                        options = options,
                        selected = options.getOrElse(1) { options.first() },
                        label = { it },
                        onSelect = {},
                    )
                }
            }
        }
    }
}
