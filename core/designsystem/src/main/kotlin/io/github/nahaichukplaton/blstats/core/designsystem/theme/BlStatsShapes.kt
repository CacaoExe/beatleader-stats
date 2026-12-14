package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Наклон боковых сторон: смещение верхнего края относительно нижнего в долях высоты кнопки. */
private const val SkewFraction = 0.28f

/** Параллелограмм с наклоном вправо, как у кнопок меню Beat Saber. */
internal val SaberButtonShape: Shape = GenericShape { size, _ ->
    val skew = size.height * SkewFraction
    moveTo(skew, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - skew, size.height)
    lineTo(0f, size.height)
    close()
}

/** Наклон сегмента переключателя в dp: как у кнопки высотой 48 dp, но не зависит от высоты сегмента. */
private val SkewedSegmentSkew = (48 * SkewFraction).dp

/**
 * Запас в пикселях, на который сегмент заходит под соседа: убирает просвет от сглаживания на наклонном стыке.
 * Меньше пикселя, чтобы затемнение соседа поверх запаса не давало заметной полосы.
 */
private const val SegmentJoinBleedPx = 0.75f

/**
 * Наклонный сегмент переключателя. Соседние сегменты заходят друг на друга на [SkewedSegmentSkew] (см.
 * `BlStatsShapes.segmentOverlap`), поэтому наклонные стороны на стыке совпадают. Со стороны соседа форма на
 * долю пикселя шире: сосед рисуется поверх и закрывает запас, а на сглаженном краю не остаётся просвета.
 * Наклон не зависит от направления письма; стороны начала и конца переставляются местами в RTL.
 */
private data class SkewedSegmentShape(val joinedAtStart: Boolean, val joinedAtEnd: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val skew = with(density) { SkewedSegmentSkew.toPx() }
        val rtl = layoutDirection == LayoutDirection.Rtl
        val bleedLeft = if (if (rtl) joinedAtEnd else joinedAtStart) SegmentJoinBleedPx else 0f
        val bleedRight = if (if (rtl) joinedAtStart else joinedAtEnd) SegmentJoinBleedPx else 0f
        val path = Path().apply {
            moveTo(skew - bleedLeft, 0f)
            lineTo(size.width + bleedRight, 0f)
            lineTo(size.width - skew + bleedRight, size.height)
            lineTo(-bleedLeft, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Формы кнопок, сегментов переключателя и плиток «Главной», независимо от цветов палитры.
 *
 * @param buttonHorizontalPadding боковое поле кнопки: наименьшее, при котором текст не заходит на край формы
 * (на наклон Skewed, скругление Pill) при шрифте до 2.0; его проверяет `BlStatsButtonTextInsetTest`
 * @param segmentShape форма сегмента переключателя по его индексу и числу сегментов
 * @param cardShape форма карточек `BlStatsCard`
 * @param cardContentInset боковой отступ содержимого карточки: у капсулы скругление съедает края
 * @param segmentHorizontalPadding боковое поле сегмента переключателя; от поля кнопки не зависит, потому что у
 * сегмента свой наклон и своя высота
 * @param segmentOverlap на сколько соседние сегменты переключателя заходят друг на друга по ширине; у наклонной
 * формы это ширина наклона, чтобы стык был сплошной наклонной линией без просвета
 */
@Suppress("LongParameterList")
@Immutable
class BlStatsShapes(
    val buttonShape: Shape,
    val buttonHorizontalPadding: Dp,
    val segmentShape: (index: Int, count: Int) -> Shape,
    val tileShape: Shape,
    val cardShape: Shape,
    val cardContentInset: Dp,
    val segmentOverlap: Dp = 0.dp,
    val segmentHorizontalPadding: Dp = buttonHorizontalPadding / 2,
)

private val CappedCapsuleMaxRadius = 48.dp

/**
 * Капсула с ограничением радиуса: невысокая карточка получается полной капсулой, у высокой
 * скругление не растёт дальше [CappedCapsuleMaxRadius], чтобы не съедать углы содержимого.
 */
@Immutable
internal data object CappedCapsuleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = minOf(size.height / 2f, with(density) { CappedCapsuleMaxRadius.toPx() })
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
    }
}

private val SkewedTileCorner = 6.dp
private val SkewedCardCorner = 12.dp
private val RoundedCardCorner = 16.dp
private val PillCardContentInset = 16.dp
private val ChamferCardCorner = 12.dp
private val RoundedButtonCorner = 10.dp
private val RoundedTileCorner = 20.dp
private val RoundedSegmentCorner = 12.dp
private const val PillPercent = 50
private val PillTileCorner = 28.dp
private val ChamferButtonCorner = 10.dp
private val ChamferTileCorner = 14.dp

/** Наклонные параллелограммы, как в исходной теме Saber. */
val SkewedShapes: BlStatsShapes = BlStatsShapes(
    buttonShape = SaberButtonShape,
    buttonHorizontalPadding = 22.dp,
    segmentShape = { index, count -> SkewedSegmentShape(joinedAtStart = index > 0, joinedAtEnd = index < count - 1) },
    tileShape = RoundedCornerShape(SkewedTileCorner),
    cardShape = RoundedCornerShape(SkewedCardCorner),
    cardContentInset = 0.dp,
    segmentOverlap = SkewedSegmentSkew,
    segmentHorizontalPadding = 14.dp,
)

/** Скруглённые прямоугольники, как в теме Dusk. */
val RoundedShapes: BlStatsShapes = BlStatsShapes(
    buttonShape = RoundedCornerShape(RoundedButtonCorner),
    buttonHorizontalPadding = 20.dp,
    segmentShape = ::roundedSegmentShape,
    tileShape = RoundedCornerShape(RoundedTileCorner),
    cardShape = RoundedCornerShape(RoundedCardCorner),
    cardContentInset = 0.dp,
)

/** Капсулы: полностью скруглённые края. */
val PillShapes: BlStatsShapes = BlStatsShapes(
    buttonShape = RoundedCornerShape(percent = PillPercent),
    buttonHorizontalPadding = 12.dp,
    segmentShape = ::pillSegmentShape,
    tileShape = RoundedCornerShape(PillTileCorner),
    cardShape = CappedCapsuleShape,
    cardContentInset = PillCardContentInset,
    segmentHorizontalPadding = 12.dp,
)

/** Прямоугольники со срезанными углами. */
val ChamferShapes: BlStatsShapes = BlStatsShapes(
    buttonShape = CutCornerShape(ChamferButtonCorner),
    buttonHorizontalPadding = 20.dp,
    segmentShape = ::chamferSegmentShape,
    tileShape = CutCornerShape(ChamferTileCorner),
    cardShape = CutCornerShape(ChamferCardCorner),
    cardContentInset = 0.dp,
)

val AllShapes: List<BlStatsShapes> = listOf(SkewedShapes, RoundedShapes, PillShapes, ChamferShapes)

internal val LocalBlStatsShapes = staticCompositionLocalOf { SkewedShapes }

/** Скругление только на внешних углах крайних сегментов, внутренние стыки прямые. */
private fun roundedSegmentShape(index: Int, count: Int): Shape = RoundedCornerShape(
    topStart = if (index == 0) RoundedSegmentCorner else 0.dp,
    bottomStart = if (index == 0) RoundedSegmentCorner else 0.dp,
    topEnd = if (index == count - 1) RoundedSegmentCorner else 0.dp,
    bottomEnd = if (index == count - 1) RoundedSegmentCorner else 0.dp,
)

/** Капсульные края только на внешних концах крайних сегментов. */
private fun pillSegmentShape(index: Int, count: Int): Shape {
    val start = if (index == 0) PillPercent else 0
    val end = if (index == count - 1) PillPercent else 0
    return RoundedCornerShape(
        topStartPercent = start,
        bottomStartPercent = start,
        topEndPercent = end,
        bottomEndPercent = end,
    )
}

/** Срез только на внешних углах крайних сегментов. */
private fun chamferSegmentShape(index: Int, count: Int): Shape {
    val start = if (index == 0) ChamferButtonCorner else 0.dp
    val end = if (index == count - 1) ChamferButtonCorner else 0.dp
    return CutCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}
