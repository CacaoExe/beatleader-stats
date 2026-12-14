package io.github.nahaichukplaton.blstats.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillAccMax
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillPassMax
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillTechMax
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.component.normalizedSkill
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * Картинки для RemoteViews. Весь виджет передаётся системе одной транзакцией (около 1 МБ), поэтому битмапы
 * маленькие: аватар и обложка до 96 px, треугольник 112 px. Фон: с Android 12 градиент 96x64 px (растягивается
 * `ContentScale.FillBounds`, плавный градиент от этого не страдает), а сплошной цвет битмапом не нужен. Ниже
 * Android 12 `cornerRadius` не работает, и фон (градиент и сплошной цвет) запекается битмапом с пропорциями виджета
 * и длинной стороной до 192 px.
 * Аппаратные битмапы в RemoteViews класть нельзя: все они ARGB_8888 в памяти.
 */

internal const val AVATAR_PX = 96
internal const val COVER_PX = 96
internal const val TRIANGLE_PX = 112
internal const val GRADIENT_WIDTH_PX = 96
internal const val GRADIENT_HEIGHT_PX = 64

/** Длинная сторона битмапа фона со скруглением (ниже Android 12): угол гладкий, RemoteViews не раздувается. */
internal const val BACKDROP_MAX_SIDE_PX = 192

private const val COVER_CORNER_FRACTION = 0.18f
private const val TRIANGLE_PADDING_FRACTION = 0.06f
private const val OUTLINE_ALPHA = 0.55f
private const val FILL_ALPHA = 0.6f
private const val STROKE_FRACTION = 0.03f
private const val PLACEHOLDER_ALPHA = 0.35f

private fun paint(block: Paint.() -> Unit = {}) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply(block)

/**
 * Диагональный градиент из верхнего левого угла в нижний правый; [alpha] — общая непрозрачность.
 * [cornerPx] — скругление углов в пикселях битмапа (ниже Android 12 `cornerRadius` в RemoteViews не работает).
 */
// Размеры и скругление нужны вместе, группировать их в объект ради одного вызова не стоит.
@Suppress("LongParameterList")
internal fun gradientBitmap(
    start: Color,
    end: Color,
    alpha: Float,
    cornerPx: Float = 0f,
    width: Int = GRADIENT_WIDTH_PX,
    height: Int = GRADIENT_HEIGHT_PX,
): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val shader = LinearGradient(
        0f,
        0f,
        width.toFloat(),
        height.toFloat(),
        start.copy(alpha = alpha).toArgb(),
        end.copy(alpha = alpha).toArgb(),
        Shader.TileMode.CLAMP,
    )
    val corner = cornerPx.coerceIn(0f, min(width, height) / 2f)
    Canvas(bitmap).drawRoundRect(
        RectF(0f, 0f, width.toFloat(), height.toFloat()),
        corner,
        corner,
        paint { this.shader = shader },
    )
    return bitmap
}

/** `cornerRadius` в RemoteViews работает только с Android 12 (API 31): ниже скругление запекается в битмап. */
internal fun cornersNeedBaking(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk < Build.VERSION_CODES.S

/**
 * Фон виджета картинкой. С [bakeCorners] (ниже Android 12) это битмап с пропорциями виджета [size] и круглыми углами
 * радиуса [cornerDp]: и градиент, и сплошная заливка. Без него (`cornerRadius` режет сам) картинка нужна только
 * градиенту, и она маленькая; сплошной фон остаётся цветом. Для прозрачного фона `null`.
 */
internal fun backdropBitmap(backdrop: WidgetBackdrop, cornerDp: Int, size: DpSize, bakeCorners: Boolean): Bitmap? {
    if (!bakeCorners) {
        return (backdrop as? WidgetBackdrop.Gradient)?.let { gradientBitmap(it.start, it.end, it.alpha) }
    }
    // Один масштаб по обеим осям, поэтому угол остаётся круглым, а не эллипсом.
    val pxPerDp = BACKDROP_MAX_SIDE_PX / max(size.width.value, size.height.value)
    val width = max(1, (size.width.value * pxPerDp).roundToInt())
    val height = max(1, (size.height.value * pxPerDp).roundToInt())
    val cornerPx = cornerDp * pxPerDp
    return when (backdrop) {
        is WidgetBackdrop.Gradient ->
            gradientBitmap(backdrop.start, backdrop.end, backdrop.alpha, cornerPx, width, height)
        is WidgetBackdrop.Solid ->
            gradientBitmap(backdrop.color, backdrop.color, backdrop.color.alpha, cornerPx, width, height)
        WidgetBackdrop.None -> null
    }
}

/** Квадрат [sizePx] со срезанным по центру исходником, обрезанный в круг. */
internal fun circleBitmap(source: Bitmap, sizePx: Int): Bitmap = maskedSquare(source, sizePx) { size ->
    Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) }
}

/** Квадрат [sizePx] со скруглёнными углами (обложка). */
internal fun roundedBitmap(source: Bitmap, sizePx: Int): Bitmap = maskedSquare(source, sizePx) { size ->
    val radius = size * COVER_CORNER_FRACTION
    Path().apply { addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Path.Direction.CW) }
}

private fun maskedSquare(source: Bitmap, sizePx: Int, mask: (Int) -> Path): Bitmap {
    val result = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    canvas.clipPath(mask(sizePx))
    // center-crop: берём наибольший центральный квадрат исходника.
    val side = min(source.width, source.height)
    val left = (source.width - side) / 2
    val top = (source.height - side) / 2
    val from = android.graphics.Rect(left, top, left + side, top + side)
    canvas.drawBitmap(source, from, RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), paint())
    return result
}

/** Заглушка вместо аватара (круг) или обложки (квадрат со скруглением), когда картинка не загрузилась. */
internal fun placeholderBitmap(sizePx: Int, color: Color, circle: Boolean): Bitmap {
    val result = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val fill = paint { this.color = color.copy(alpha = PLACEHOLDER_ALPHA).toArgb() }
    val canvas = Canvas(result)
    if (circle) {
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, fill)
    } else {
        val radius = sizePx * COVER_CORNER_FRACTION
        canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, fill)
    }
    return result
}

/** Точка в долях стороны (0..1) квадратного битмапа треугольника. */
internal data class UnitPoint(val x: Float, val y: Float)

/** Три вершины треугольника навыков игрока и опорного треугольника в долях стороны битмапа. */
internal data class SkillPolygon(
    val tech: UnitPoint,
    val acc: UnitPoint,
    val pass: UnitPoint,
)

private const val HALF = 0.5f
private const val VERTICES = 3f
private val TriangleHeight = (sqrt(3.0) / 2).toFloat()

/**
 * Вершины как у [io.github.nahaichukplaton.blstats.core.designsystem.component.SkillTriangle]: опорный треугольник с
 * вершинами Tech сверху слева, Acc сверху справа и Pass снизу; вершина игрока движется от центра к опорной по доле
 * `normalizedSkill`. Геометрия считается здесь, потому что в дизайн-системе она `internal`.
 *
 * @return `reference` и `player` в долях квадрата 1x1, отступ [TRIANGLE_PADDING_FRACTION] с каждой стороны.
 */
internal fun skillPolygons(skills: SkillValues): Pair<SkillPolygon, SkillPolygon> {
    val pad = TRIANGLE_PADDING_FRACTION
    val width = 1f - 2 * pad
    val height = width * TriangleHeight
    val top = (1f - height) / 2
    fun point(x: Float, y: Float) = UnitPoint(pad + x * width, top + y * width)
    val tech = point(0f, 0f)
    val acc = point(1f, 0f)
    val pass = point(HALF, TriangleHeight)
    val center = UnitPoint((tech.x + acc.x + pass.x) / VERTICES, (tech.y + acc.y + pass.y) / VERTICES)
    val scale = max(skills.scale, 1.0)
    fun toward(reference: UnitPoint, value: Double, axisMax: Double): UnitPoint {
        val fraction = normalizedSkill(value, axisMax, scale).toFloat()
        return UnitPoint(center.x + (reference.x - center.x) * fraction, center.y + (reference.y - center.y) * fraction)
    }
    return SkillPolygon(tech, acc, pass) to SkillPolygon(
        tech = toward(tech, skills.tech, SkillTechMax),
        acc = toward(acc, skills.acc, SkillAccMax),
        pass = toward(pass, skills.pass, SkillPassMax),
    )
}

/** Мини-треугольник навыков: опорный контур и заливка игрока градиентом акцентов. */
internal fun skillTriangleBitmap(
    skills: SkillValues,
    sizePx: Int,
    accentStart: Color,
    accentEnd: Color,
    outline: Color,
): Bitmap {
    val (reference, player) = skillPolygons(skills)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val side = sizePx.toFloat()
    fun SkillPolygon.path() = Path().apply {
        moveTo(tech.x * side, tech.y * side)
        lineTo(acc.x * side, acc.y * side)
        lineTo(pass.x * side, pass.y * side)
        close()
    }
    val stroke = max(1f, side * STROKE_FRACTION)
    val fillShader = LinearGradient(
        0f,
        0f,
        side,
        side,
        accentStart.copy(alpha = FILL_ALPHA).toArgb(),
        accentEnd.copy(alpha = FILL_ALPHA).toArgb(),
        Shader.TileMode.CLAMP,
    )
    canvas.drawPath(player.path(), paint { shader = fillShader })
    canvas.drawPath(
        player.path(),
        paint {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = accentEnd.toArgb()
        },
    )
    canvas.drawPath(
        reference.path(),
        paint {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = outline.copy(alpha = OUTLINE_ALPHA).toArgb()
        },
    )
    return bitmap
}
