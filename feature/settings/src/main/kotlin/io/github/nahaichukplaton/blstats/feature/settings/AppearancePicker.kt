package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

private const val WideColumns = 4
private const val NarrowColumns = 2
private val MinWideItemWidth = 80.dp
private const val LabelMaxLines = 3
private val PreviewHeight = 56.dp
private val ItemCorner = 12.dp
private val ItemSpacing = 8.dp
private val SelectedBorderWidth = 2.dp
private val UnselectedBorderWidth = 1.dp
private val ItemPadding = 4.dp
private val LabelHyphens = Hyphens.Auto
private val LabelLineBreak = LineBreak.Paragraph
private const val SelectedFillAlpha = 0.15f

/** Лёгкая заливка выбранной плашки: акцент темы с прозрачностью 15%. */
internal fun selectedTileFill(accent: Color): Color = accent.copy(alpha = SelectedFillAlpha)

/**
 * Сетка вариантов с миниатюрой и подписью: четыре в ряд, если ширина ячейки при четырёх колонках, делённая на масштаб
 * шрифта, не меньше 80 dp, иначе по две; ячейки равной ширины, неполный последний ряд не растягивается.
 * Выбранный вариант обведён градиентом акцентов темы и залит лёгким акцентом.
 * Повторное нажатие на выбранный [onSelect] не вызывает.
 *
 * @param preview миниатюра варианта, получает высоту 56 dp на всю ширину ячейки
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> AppearancePicker(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    preview: @Composable (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = BlStatsTheme.palette
    val shape = RoundedCornerShape(ItemCorner)
    val fontScale = LocalDensity.current.fontScale
    val baseStyle = MaterialTheme.typography.labelMedium
    val labelStyle = remember(baseStyle) { baseStyle.copy(hyphens = LabelHyphens, lineBreak = LabelLineBreak) }
    BoxWithConstraints(modifier = modifier) {
        val wideItemWidth = (maxWidth - ItemSpacing * (WideColumns - 1)) / WideColumns
        val columns = if (wideItemWidth / fontScale >= MinWideItemWidth) WideColumns else NarrowColumns
        // Ширина в целых пикселях с округлением вниз: Dp на дробной плотности округляется вверх,
        // и ряд не вмещает последнюю колонку.
        val density = LocalDensity.current
        val spacingPx = with(density) { ItemSpacing.roundToPx() }
        val itemWidthPx = (constraints.maxWidth - spacingPx * (columns - 1)) / columns
        val itemWidth = with(density) { itemWidthPx.toDp() }
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ItemSpacing),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
            maxItemsInEachRow = columns,
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val border = if (isSelected) {
                    Modifier.border(
                        width = SelectedBorderWidth,
                        brush = Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd)),
                        shape = shape,
                    )
                } else {
                    Modifier.border(
                        width = UnselectedBorderWidth,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = shape,
                    )
                }
                val fill = if (isSelected) {
                    Modifier.background(selectedTileFill(palette.accentStart), shape)
                } else {
                    Modifier
                }
                Column(
                    modifier = Modifier
                        .width(itemWidth)
                        .clip(shape)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { if (!isSelected) onSelect(option) },
                        )
                        .then(fill)
                        .then(border)
                        .padding(ItemPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(ItemPadding),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().height(PreviewHeight)) { preview(option) }
                    Text(
                        text = label(option),
                        style = labelStyle,
                        textAlign = TextAlign.Center,
                        maxLines = LabelMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
