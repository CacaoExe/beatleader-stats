package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllPalettes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BackgroundScrimAlpha
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PaletteBackground

/**
 * Фон всех экранов: картинка или градиент (вертикальный, диагональный, радиальный) из палитры,
 * затемнённые чёрным слоем. Вид фона задаёт `PaletteBackground` текущей палитры. Содержимое рисуется прямо поверх фона.
 *
 * Фон — плавный градиент без деталей, поэтому тянется под любой размер и ориентацию экрана без обрезки.
 * Затемнение нужно для текста: он лежит на градиенте без подложки.
 */
@Composable
fun BlStatsBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    // Цвет текста по умолчанию задаётся здесь: фон рисует не Surface, а прозрачный Scaffold своего цвета
    // не подставляет, и текст без явного цвета иначе остаётся чёрным.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .paletteBackground(BlStatsTheme.palette.background)
                .drawBehind { drawRect(color = Color.Black, alpha = BackgroundScrimAlpha) },
            content = content,
        )
    }
}

@Composable
internal fun Modifier.paletteBackground(background: PaletteBackground): Modifier = when (background) {
    is PaletteBackground.Image -> paint(
        painter = painterResource(background.resId),
        contentScale = ContentScale.FillBounds,
    )
    is PaletteBackground.VerticalGradient -> drawBehind {
        drawRect(brush = Brush.verticalGradient(background.colors))
    }
    is PaletteBackground.DiagonalGradient -> drawBehind {
        drawRect(
            brush = Brush.linearGradient(
                colors = background.colors,
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
    }
    is PaletteBackground.RadialGlow -> drawBehind {
        drawRect(
            brush = Brush.radialGradient(
                colors = background.colors,
                center = Offset(size.width / 2f, 0f),
                radius = maxOf(size.width, size.height),
            ),
        )
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun BlStatsBackgroundPreview() {
    BlStatsTheme {
        BlStatsBackground {}
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun BlStatsBackgroundWithTextPreview() {
    BlStatsTheme {
        BlStatsBackground {
            Column(modifier = Modifier.padding(horizontal = 32.dp, vertical = 48.dp)) {
                repeat(PreviewLines) { index ->
                    Text(text = "Line ${index + 1} on the gradient", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Secondary text",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun BlStatsBackgroundPalettesPreview() {
    Row(modifier = Modifier.fillMaxSize()) {
        AllPalettes.forEach { palette ->
            BlStatsTheme(palette = palette) {
                BlStatsBackground(modifier = Modifier.weight(1f)) {}
            }
        }
    }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun BlStatsBackgroundLandscapePreview() {
    BlStatsTheme {
        BlStatsBackground {}
    }
}

private const val PreviewLines = 12
