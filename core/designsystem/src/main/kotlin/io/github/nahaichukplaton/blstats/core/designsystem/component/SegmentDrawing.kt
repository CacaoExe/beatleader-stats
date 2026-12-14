package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val SegmentBorderWidth = 1.dp
private const val UnselectedFillAlpha = 0.35f

/** Затемнение сегмента только вне заливки: под заливкой его нет, поэтому на стыке заливок нет тёмной полосы. */
internal fun DrawScope.drawSegmentDim(from: Float, to: Float) {
    val dim = Color.Black.copy(alpha = UnselectedFillAlpha)
    if (to <= from) {
        drawRect(dim)
        return
    }
    val fillLeft = size.width * from
    val fillRight = size.width * to
    drawRect(dim, size = Size(fillLeft, size.height))
    drawRect(dim, topLeft = Offset(fillRight, 0f), size = Size(size.width - fillRight, size.height))
}

/**
 * Рамка невыбранного сегмента. Обводка вдвое толще: внешняя половина срезается обрезкой по форме сегмента.
 * Стороны, где сегмент граничит с соседом, сдвинуты за край обрезки: на стыке линии нет, а верхняя и нижняя
 * стороны идут до стыка.
 */
internal fun DrawScope.drawSegmentBorder(shape: Shape, color: Color, joinedAtStart: Boolean, joinedAtEnd: Boolean) {
    val push = SegmentBorderWidth.toPx() * 2
    val rtl = layoutDirection == LayoutDirection.Rtl
    val pushLeft = if (if (rtl) joinedAtEnd else joinedAtStart) push else 0f
    val pushRight = if (if (rtl) joinedAtStart else joinedAtEnd) push else 0f
    val outline = shape.createOutline(Size(size.width + pushLeft + pushRight, size.height), layoutDirection, this)
    translate(left = -pushLeft) {
        drawOutline(outline = outline, color = color, style = Stroke(width = SegmentBorderWidth.toPx() * 2))
    }
}
