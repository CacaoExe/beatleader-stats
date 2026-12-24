package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette

// Все глубины отсчитываются от края плитки внутрь.

/** Толщина рамки. Полоса от неё до [FaceDepth] — затемнённая внутренняя грань канта. */
private val FrameDepth = 4.8.dp
private val FaceDepth = 4.dp

/** Неоновая линия занимает полосу [NeonStart]..[NeonEnd]. */
private val NeonStart = 1.9.dp
private val NeonEnd = 2.9.dp

/** Отсвет неона на канте по обе стороны от линии. */
private val InnerBleedEnd = 3.4.dp
private val OuterBleedStart = 1.5.dp

/** Блик по внешней грани. */
private val HighlightDepth = 0.5.dp

/** Ступени свечения: штрихи складываются, поэтому оно гаснет по мере удаления от рамки. */
private val OuterGlowDepths = listOf(5.dp, 4.3.dp, 3.6.dp, 2.9.dp, 2.2.dp, 1.5.dp, 0.8.dp)
private val InnerGlowDepths = listOf(8.dp, 6.8.dp, 5.8.dp)

/**
 * Тень под плиткой: смещение вниз и ступени; вместе не дальше 5 dp. Каждая ступень не мельче смещения, иначе
 * у самого края под плиткой ложится меньше штрихов, чем чуть дальше, и там остаётся светлая полоса.
 */
private val ShadowOffset = 1.dp
private val ShadowDepths = listOf(4.dp, 3.dp, 2.dp, 1.dp)

private const val ShadowAlpha = 0.09f
private const val OuterGlowAlpha = 0.035f
private const val InnerGlowAlpha = 0.05f
private const val HighlightAlpha = 0.22f

/** Во сколько раз темнее акцента (по sRGB-каналам): кант, отсвет неона на нём и внутренняя грань. */
private const val RimShade = 0.5f
private const val BleedShade = 0.69f
private const val FaceShade = 0.36f

/** Серый отсвет на внутренней грани: в образце она не только темнее канта, но и менее насыщенная. */
private const val FaceGrey = 0.11f

/** Насколько неон светлее акцента. Больше — линия выгорает в белый. */
private const val NeonWhite = 0.12f

/**
 * Объёмная рамка «неон» плиток «Главной»: тёмный металлический кант толщиной 4,8 dp, внутри него светящаяся
 * линия градиентом `accentStart` → `accentEnd`, вокруг мягкое свечение и тень снизу.
 * Заливка та же, что у [blStatsPlate]. Кант и неон рисуются поверх содержимого и ripple, заливка и внутреннее
 * свечение — под ними.
 *
 * Полосы параллельны краю при любой форме: это штрихи самого контура шириной вдвое больше нужной глубины,
 * внутренняя половина которых остаётся после обрезки по форме. Уменьшать форму нельзя: у неё не меняется
 * радиус угла. Свечение и тень выходят за плитку не дальше 5 dp.
 *
 * Модификатор не composable, как [blStatsPlate]; клик (`clickable`) добавляется после него.
 */
fun Modifier.blStatsNeonPlate(palette: BlStatsPalette, shape: Shape): Modifier = this
    .drawWithCache {
        val path = outlinePath(shape)
        val brush = accentBrush(palette) { it }
        val glow = OuterGlowDepths.map { bandStroke(it, StrokeJoin.Round) }
        val shadow = ShadowDepths.map { bandStroke(it, StrokeJoin.Round) }
        onDrawBehind {
            // Только снаружи: под полупрозрачной заливкой наружное свечение легло бы вторым слоем.
            clipPath(path, ClipOp.Difference) {
                translate(top = ShadowOffset.toPx()) {
                    shadow.forEach { drawPath(path, Color.Black, ShadowAlpha, it) }
                }
                glow.forEach { drawPath(path, brush, OuterGlowAlpha, it) }
            }
        }
    }
    .clip(shape)
    .background(plateFillBrush(palette))
    .drawWithCache {
        val path = outlinePath(shape)
        val accent = accentBrush(palette) { it }
        val glow = InnerGlowDepths.map { bandStroke(it) }
        val rim = accentBrush(palette) { it.shaded(RimShade) }
        val bleed = accentBrush(palette) { it.shaded(BleedShade) }
        // От широкой полосы к узкой: каждая следующая закрывает внешнюю часть предыдущей.
        val bands = listOf(
            accentBrush(palette) { it.shaded(FaceShade, FaceGrey) } to bandStroke(FrameDepth),
            rim to bandStroke(FaceDepth),
            bleed to bandStroke(InnerBleedEnd),
            accentBrush(palette) { lerp(it, Color.White, NeonWhite) } to bandStroke(NeonEnd),
            bleed to bandStroke(NeonStart),
            rim to bandStroke(OuterBleedStart),
        )
        // Свет сверху слева: блик гаснет к правому нижнему углу.
        val highlight = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = HighlightAlpha), Color.Transparent),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
        val highlightStroke = bandStroke(HighlightDepth)
        onDrawWithContent {
            glow.forEach { drawPath(path, accent, InnerGlowAlpha, it) }
            drawContent()
            bands.forEach { (brush, stroke) -> drawPath(path, brush, style = stroke) }
            drawPath(path, highlight, style = highlightStroke)
        }
    }

private fun CacheDrawScope.outlinePath(shape: Shape): Path =
    Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@outlinePath)) }

/** Штрих по контуру, от которого внутри формы остаётся полоса глубиной [depth]. */
private fun CacheDrawScope.bandStroke(depth: Dp, join: StrokeJoin = StrokeJoin.Miter): Stroke =
    Stroke(width = depth.toPx() * 2, join = join)

/** Не `lerp` с чёрным: тот смешивает в Oklab, и кант выходит заметно темнее образца. */
private fun Color.shaded(factor: Float, grey: Float = 0f): Color =
    Color(red * factor + grey, green * factor + grey, blue * factor + grey)

private fun accentBrush(palette: BlStatsPalette, tone: (Color) -> Color): Brush =
    Brush.horizontalGradient(listOf(tone(palette.accentStart), tone(palette.accentEnd)))
