package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BackgroundScrimAlpha
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.DuskPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SakuraPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ToxicPalette

private val SwatchCorner = 8.dp

// Кнопка берёт форму при настоящей высоте ~40 dp и уменьшается целиком, поэтому формы различимы как у кнопок.
private val SwatchButtonWidth = 80.dp
private val SwatchButtonHeight = 40.dp
private const val SwatchButtonScale = 0.5f

/**
 * Миниатюра сочетания цветов и формы кнопки: фон палитры с затемнением и маленькая кнопка формы
 * [BlStatsShapes.buttonShape] с заливкой палитры, без текста. Размер задаёт [modifier].
 */
@Composable
fun PaletteSwatch(
    palette: BlStatsPalette,
    shapes: BlStatsShapes,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(SwatchCorner))
            .paletteBackground(palette.background)
            .drawBehind { drawRect(color = Color.Black, alpha = BackgroundScrimAlpha) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .requiredSize(SwatchButtonWidth, SwatchButtonHeight)
                .graphicsLayer {
                    scaleX = SwatchButtonScale
                    scaleY = SwatchButtonScale
                }
                .clip(shapes.buttonShape)
                .background(Brush.horizontalGradient(listOf(palette.buttonFillStart, palette.buttonFillEnd))),
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun PaletteSwatchPreview() {
    Row(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        AllShapes.zip(listOf(SaberPalette, DuskPalette, ToxicPalette, SakuraPalette)).forEach { (shapes, palette) ->
            PaletteSwatch(
                palette = palette,
                shapes = shapes,
                modifier = Modifier.width(80.dp).height(56.dp).padding(4.dp),
            )
        }
    }
}
