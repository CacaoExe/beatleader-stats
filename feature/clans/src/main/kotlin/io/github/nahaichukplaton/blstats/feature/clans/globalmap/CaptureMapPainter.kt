package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import android.graphics.Paint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor

/** Яркость, с которой точка видна и на самом светлом месте фона любой темы (оранжевый низ Dusk): контраст 3 к 1. */
private const val MinLuminance = 0.26f
private const val LightenStep = 0.05f

/** Кегль тега: у самого маленького клана [MinTagSize], дальше растёт вместе с радиусом участка. */
private const val MinTagSize = 10f
private const val TagSizePerRadius = 0.5f

/**
 * Предел увеличения тегов вслед за системным шрифтом: участки от шрифта не растут, и двойной тег закрыл бы соседей.
 * Полным размером теги написаны в списке кланов.
 */
private const val MaxTagFontScale = 1.3f
private const val TagAlpha = 0.9f
private const val TagShadowBlur = 8f

/**
 * Участок с меньшим радиусом тег закрыл бы целиком, поэтому его тег стоит под участком. Пока карта мелкая, места там
 * может не быть; тогда тега нет, чтобы не путать, чей это участок.
 */
private const val TagInsideMinRadius = 5f

/** Доля радиуса, которую у ничьей занимает цвет владельца; остальное — белое кольцо. */
private const val TieCoreFraction = 0.55f
private const val TieRingColor = android.graphics.Color.WHITE

private const val RectSize = 4
private const val LastEdge = 3

/** Осветляет цвет клана, если на тёмном фоне его не видно (у CATT это `#0400ff`); остальные не меняет. */
internal fun visibleOnDark(color: Color): Color {
    var result = color
    var amount = 0f
    while (result.luminance() < MinLuminance && amount < 1f) {
        amount += LightenStep
        result = lerp(color, Color.White, amount.coerceAtMost(1f))
    }
    return result
}

internal class TerritoryLook(val territory: MapTerritory, val color: Int, val tag: TextLayoutResult?)

/** Тексты тегов измеряются здесь один раз; при отрисовке их размер не меняется, как бы ни приблизили карту. */
@Composable
internal fun rememberCaptureMapPainter(layout: GlobalMapLayout): CaptureMapPainter {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val base = MaterialTheme.typography.titleLarge
    val tagColor = MaterialTheme.colorScheme.onSurface.copy(alpha = TagAlpha)
    val noColor = MaterialTheme.colorScheme.primary
    val noOwner = MaterialTheme.colorScheme.onSurfaceVariant
    val fontScale = LocalDensity.current.fontScale
    val shrink = fontScale.coerceAtMost(MaxTagFontScale) / fontScale
    return remember(layout, measurer, base, tagColor, noColor, noOwner, shrink) {
        val looks = layout.territories.map { territory ->
            val clan = territory.clan
            val color = if (clan == null) noOwner else parseHexColor(clan.color) ?: noColor
            val size = ((MinTagSize + territory.radius * TagSizePerRadius) * shrink).sp
            TerritoryLook(
                territory = territory,
                color = visibleOnDark(color).toArgb(),
                tag = clan?.let {
                    val style = base.copy(
                        color = tagColor,
                        fontSize = size,
                        lineHeight = size,
                        fontWeight = FontWeight.Black,
                        shadow = Shadow(color = Color.Black, blurRadius = TagShadowBlur),
                    )
                    measurer.measure(text = it.tag, style = style, maxLines = 1, softWrap = false)
                },
            )
        }
        CaptureMapPainter(layout, looks)
    }
}

/**
 * Рисует карту захватов. Кадр обходится без новых объектов: видимые точки каждого вида складываются в один и тот же
 * буфер и уходят на холст одним вызовом. `drawPoints` из Compose рисует точки по одной, поэтому холст системный.
 */
internal class CaptureMapPainter(private val layout: GlobalMapLayout, private val looks: List<TerritoryLook>) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val buffer = FloatArray(looks.maxOfOrNull { look -> look.territory.dots.maxOf { it.xy.size } } ?: 0)

    /** Края уже нарисованных тегов подряд: левый, верхний, правый, нижний. */
    private val taken = FloatArray(looks.size * RectSize)
    private var takenCount = 0

    /** Вызывать только в фазе отрисовки: [buffer] и [taken] общие для всех кадров. */
    fun draw(scope: DrawScope, viewport: MapViewport, camera: MapCamera) {
        for (i in looks.indices) drawDots(scope, looks[i], viewport, camera)
        // От крупных кланов к мелким: тег, которому не хватило места, появится, когда карту приблизят.
        takenCount = 0
        for (i in looks.indices) drawTag(scope, looks[i], viewport, camera)
    }

    private fun drawDots(scope: DrawScope, look: TerritoryLook, viewport: MapViewport, camera: MapCamera) {
        val territory = look.territory
        val scale = viewport.scale(camera)
        val x = viewport.screenX(camera, territory.x)
        val y = viewport.screenY(camera, territory.y)
        val radius = territory.radius * scale
        if (!viewport.sees(x - radius, y - radius, x + radius, y + radius)) return
        val canvas = scope.drawContext.canvas.nativeCanvas
        for (i in territory.dots.indices) {
            val batch = territory.dots[i]
            val dotRadius = batch.size.radius * scale
            val count = collectVisible(batch, dotRadius, viewport, camera)
            paint.strokeWidth = 2 * dotRadius
            paint.color = if (batch.isTie) TieRingColor else look.color
            canvas.drawPoints(buffer, 0, count, paint)
            if (batch.isTie) {
                paint.strokeWidth = 2 * dotRadius * TieCoreFraction
                paint.color = look.color
                canvas.drawPoints(buffer, 0, count, paint)
            }
        }
    }

    /** Переводит точки [batch], попавшие на экран, в пиксели в [buffer]; возвращает, сколько чисел записано. */
    private fun collectVisible(batch: DotBatch, dotRadius: Float, viewport: MapViewport, camera: MapCamera): Int {
        var count = 0
        for (i in batch.leaderboardIds.indices) {
            val x = viewport.screenX(camera, batch.xy[2 * i])
            val y = viewport.screenY(camera, batch.xy[2 * i + 1])
            val visible = x > -dotRadius && x < viewport.width + dotRadius &&
                y > -dotRadius && y < viewport.height + dotRadius
            if (visible) {
                buffer[count++] = x
                buffer[count++] = y
            }
        }
        return count
    }

    private fun drawTag(scope: DrawScope, look: TerritoryLook, viewport: MapViewport, camera: MapCamera) {
        val tag = look.tag ?: return
        val territory = look.territory
        val left = viewport.screenX(camera, territory.x) - tag.size.width / 2f
        val middle = viewport.screenY(camera, territory.y)
        val isUnder = territory.radius < TagInsideMinRadius
        val top = if (isUnder) {
            middle + territory.radius * viewport.scale(camera)
        } else {
            middle - tag.size.height / 2f
        }
        val right = left + tag.size.width
        val bottom = top + tag.size.height
        val hasRoom = viewport.sees(left, top, right, bottom) &&
            !overlapsTaken(left, top, right, bottom) &&
            !(isUnder && coversNeighbour(territory, left, top, right, bottom, viewport, camera))
        if (!hasRoom) return
        val at = takenCount * RectSize
        taken[at] = left
        taken[at + 1] = top
        taken[at + 2] = right
        taken[at + LastEdge] = bottom
        takenCount++
        scope.drawText(tag, topLeft = Offset(left, top))
    }

    @Suppress("LongParameterList") // Края тега отдельными числами: прямоугольник создавал бы объект на каждый кадр.
    private fun coversNeighbour(
        own: MapTerritory,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        viewport: MapViewport,
        camera: MapCamera,
    ): Boolean = layout.touchesOtherTerritory(
        own = own,
        left = viewport.mapX(camera, left),
        top = viewport.mapY(camera, top),
        right = viewport.mapX(camera, right),
        bottom = viewport.mapY(camera, bottom),
    )

    private fun overlapsTaken(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        for (i in 0 until takenCount) {
            val at = i * RectSize
            val apart = right < taken[at] || left > taken[at + 2] ||
                bottom < taken[at + 1] || top > taken[at + LastEdge]
            if (!apart) return true
        }
        return false
    }
}
