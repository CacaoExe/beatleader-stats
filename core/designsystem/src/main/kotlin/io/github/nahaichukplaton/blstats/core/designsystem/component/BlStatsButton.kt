package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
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

private val ButtonMinHeight = 44.dp
private val ButtonBorderWidth = 1.5.dp

/** Рамка кнопки без заливки: тоньше, чем у Secondary, чтобы кнопка не спорила с цифрами карточки. */
private val OutlineBorderWidth = 1.dp
private const val SecondaryFillAlpha = 0.35f
private const val DisabledAlpha = 0.4f

/**
 * Кнопка в стиле темы: заливка берётся из палитры, форма из [BlStatsShapes] (у наклонной формы параллелограмм), жирный
 * курсив. Кнопки действий в приложении рисуются через неё, а не через Material `Button`,
 * `OutlinedButton` и `FilledTonalButton`.
 *
 * Область нажатия не меньше 48 dp, даже если сама кнопка ниже.
 *
 * [pressScale] включает сжатие кнопки на время нажатия (см. [Modifier.pressScale]); по умолчанию выключено.
 */
@Composable
fun BlStatsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BlStatsButtonStyle = BlStatsButtonStyle.Primary,
    enabled: Boolean = true,
    pressScale: Boolean = false,
) {
    val palette = BlStatsTheme.palette
    val shapes = BlStatsTheme.shapes
    val primary = style == BlStatsButtonStyle.Primary
    val fill = when (style) {
        BlStatsButtonStyle.Primary -> Brush.horizontalGradient(listOf(palette.buttonFillStart, palette.buttonFillEnd))
        BlStatsButtonStyle.Secondary -> Brush.horizontalGradient(
            listOf(Color.Black.copy(alpha = SecondaryFillAlpha), Color.Black.copy(alpha = SecondaryFillAlpha)),
        )
        BlStatsButtonStyle.Outline -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }
    val borderWidth = when (style) {
        BlStatsButtonStyle.Primary -> null
        BlStatsButtonStyle.Secondary -> ButtonBorderWidth
        BlStatsButtonStyle.Outline -> OutlineBorderWidth
    }
    val border = if (borderWidth == null) {
        Modifier
    } else {
        Modifier.border(
            width = borderWidth,
            brush = Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd)),
            shape = shapes.buttonShape,
        )
    }
    // Источник нужен только для сжатия при нажатии; без opt-in кнопка ведёт себя как раньше.
    val interactionSource = if (pressScale) remember { MutableInteractionSource() } else null
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else DisabledAlpha)
            .then(if (interactionSource != null) Modifier.pressScale(interactionSource) else Modifier)
            .defaultMinSize(minHeight = ButtonMinHeight)
            .clip(shapes.buttonShape)
            .background(fill)
            .then(border)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            // Боковое поле задаёт форма: у наклонной формы оно шире, края съедают часть ширины.
            .padding(horizontal = shapes.buttonHorizontalPadding, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (primary) Color.White else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview
@Composable
private fun BlStatsButtonPreview() {
    ButtonPreviewContent(SaberPalette, SkewedShapes)
}

@Preview
@Composable
private fun BlStatsButtonDuskPreview() {
    ButtonPreviewContent(DuskPalette, RoundedShapes)
}

@Preview
@Composable
private fun BlStatsButtonPillPreview() {
    ButtonPreviewContent(SaberPalette, PillShapes)
}

@Preview
@Composable
private fun BlStatsButtonChamferPreview() {
    ButtonPreviewContent(SaberPalette, ChamferShapes)
}

@Composable
private fun ButtonPreviewContent(palette: BlStatsPalette, shapes: BlStatsShapes) {
    BlStatsTheme(palette = palette, shapes = shapes) {
        BlStatsBackground {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BlStatsButton(text = "Scores", onClick = {}, modifier = Modifier.fillMaxWidth())
                BlStatsButton(
                    text = "Unpin my profile",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    style = BlStatsButtonStyle.Secondary,
                )
                BlStatsButton(text = "Retry", onClick = {})
                BlStatsButton(text = "Watch full replay", onClick = {}, enabled = false)
            }
        }
    }
}
