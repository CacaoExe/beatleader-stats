package io.github.nahaichukplaton.blstats.core.designsystem.component

import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Текст кнопки не заходит на край формы: ни на наклон Skewed, ни на скругление Pill, ни на срез Chamfer.
 *
 * Кнопка рисуется главной (текст белый на тёмной заливке) на пурпурной подложке. Белые пиксели — это глифы,
 * непурпурные — сама кнопка. Для каждого глифа считаем горизонтальное расстояние до края контура формы.
 * Растяжка кнопки по ширине не нужна: хуже всего, когда текст упирается в поля, поэтому берём кнопку по ширине
 * текста, в том числе с переносом на две и три строки.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlStatsButtonTextInsetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

    private var shapes by mutableStateOf(SkewedShapes)
    private var fontScale by mutableStateOf(1f)
    private var label by mutableStateOf("")
    private var maxWidth by mutableStateOf(300.dp)

    private fun show() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    Box(Modifier.size(420.dp, 280.dp).background(Backdrop), contentAlignment = Alignment.Center) {
                        Box(Modifier.widthIn(max = maxWidth)) { BlStatsButton(text = label, onClick = {}) }
                    }
                }
            }
        }
    }

    private fun Outline.toAndroidPath(): Path = when (this) {
        is Outline.Generic -> path.asAndroidPath()
        // У форм кнопок скругление одинаковое во всех углах.
        is Outline.Rounded -> Path().apply {
            val r = roundRect
            val rx = r.topLeftCornerRadius.x
            val ry = r.topLeftCornerRadius.y
            addRoundRect(RectF(r.left, r.top, r.right, r.bottom), rx, ry, Path.Direction.CW)
        }
        is Outline.Rectangle -> Path().apply {
            addRect(RectF(rect.left, rect.top, rect.right, rect.bottom), Path.Direction.CW)
        }
    }

    private fun isBackdrop(color: Color) =
        abs(color.red - Backdrop.red) < BACKDROP_TOLERANCE &&
            abs(color.green - Backdrop.green) < BACKDROP_TOLERANCE &&
            abs(color.blue - Backdrop.blue) < BACKDROP_TOLERANCE

    private fun isGlyph(color: Color) =
        color.red > GLYPH_LEVEL && color.green > GLYPH_LEVEL && color.blue > GLYPH_LEVEL

    /** Прямоугольник кнопки на снимке: всё, что не подложка. Заливка главной кнопки непрозрачная. */
    private fun buttonBounds(pixels: PixelMap): Bounds {
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                if (isBackdrop(pixels[x, y])) continue
                left = minOf(left, x)
                right = maxOf(right, x)
                top = minOf(top, y)
                bottom = maxOf(bottom, y)
            }
        }
        return Bounds(left, top, right, bottom)
    }

    /** Границы внутренности контура в строке: слева и справа. */
    private fun rowExtent(region: Region, row: Int, width: Int): Pair<Int, Int> {
        val inside = (0 until width).filter { region.contains(it, row) }
        return inside.first() to inside.last()
    }

    /** Наименьшее расстояние в dp от пикселя глифа до края контура по горизонтали; `null`, если глифов нет. */
    private fun worstMarginDp(pixels: PixelMap): Float? {
        val density = composeRule.density.density
        val bounds = buttonBounds(pixels)
        val left = bounds.left
        val top = bounds.top
        val width = bounds.right - left + 1
        val height = bounds.bottom - top + 1
        val outline = shapes.buttonShape.createOutline(
            Size(width.toFloat(), height.toFloat()),
            LayoutDirection.Ltr,
            Density(density),
        )
        val region = Region().apply { setPath(outline.toAndroidPath(), Region(0, 0, width, height)) }
        var worst: Int? = null
        for (y in top..bounds.bottom) {
            val (from, to) = rowExtent(region, y - top, width)
            for (x in left..bounds.right) {
                if (!isGlyph(pixels[x, y])) continue
                val margin = minOf(x - left - from, to - (x - left))
                worst = minOf(worst ?: margin, margin)
            }
        }
        return worst?.let { it / density }
    }

    private fun margin(text: String, width: Dp): Float {
        label = text
        maxWidth = width
        composeRule.waitForIdle()
        return checkNotNull(worstMarginDp(composeRule.onRoot().captureToImage().toPixelMap())) { "no text in '$text'" }
    }

    @Test
    fun `text stays clear of the edge in every shape and at every font size`() {
        show()

        AllShapes.forEachIndexed { index, shape ->
            shapes = shape
            listOf(1f, FONT_SCALE_LARGE, FONT_SCALE_MAX).forEach { scale ->
                fontScale = scale
                LABELS.forEach { text ->
                    // Перенесённый текст занимает всю ширину, которую ему дали, а строки внутри центруются; хуже
                    // всего, когда самая длинная строка почти равна ширине. Перебираем ширины с шагом, чтобы такие
                    // совпадения попали в выборку.
                    WIDTHS.forEach { width ->
                        val margin = margin(text, width)
                        assertTrue(
                            "shapes #$index, font $scale, '$text' in $width: margin $margin dp",
                            margin >= MIN_MARGIN_DP,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `the test can see a glyph touching the edge`() {
        // Контроль самого теста: с полем в 2 dp текст у наклонной формы упирается в край.
        show()
        shapes = BlStatsShapes(
            buttonShape = SkewedShapes.buttonShape,
            buttonHorizontalPadding = 2.dp,
            segmentShape = SkewedShapes.segmentShape,
            tileShape = SkewedShapes.tileShape,
            cardShape = SkewedShapes.cardShape,
            cardContentInset = SkewedShapes.cardContentInset,
        )
        fontScale = FONT_SCALE_LARGE

        // Текст в одну строку, кнопка по его ширине: поля как раз и держат его от края.
        val m = margin("Retry", 300.dp)
        assertTrue("margin $m", m < MIN_MARGIN_DP)
    }

    private companion object {
        val Backdrop = Color(1f, 0f, 1f)
        const val BACKDROP_TOLERANCE = 0.04f
        const val GLYPH_LEVEL = 0.85f
        const val MIN_MARGIN_DP = 1.5f
        const val FONT_SCALE_LARGE = 1.3f
        const val FONT_SCALE_MAX = 2f

        /** Самые длинные подписи приложения и карточки сравнения на английском и русском. */
        val LABELS = listOf("Compare stats", "Watch full replay", "Open Pilot_exe’s score", "Сравнить", "Retry")

        /** Ширины от очень узкой до той, где подпись помещается в одну строку. */
        val WIDTHS = (96..300 step WIDTH_STEP).map { it.dp } + 300.dp
        const val WIDTH_STEP = 12
    }
}
