package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import android.graphics.Paint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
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

/** Размеры тега от полного к самому мелкому: меньшие берутся, когда полный лёг бы на соседний участок. */
private val TagShrinks = listOf(1f, 0.75f, 0.55f)

/** Чёрный контур букв, снаружи видна половина. Без него светлый тег теряется на жёлтых и зелёных точках. */
private val TagOutlineWidth = 3.dp

/** Доля радиуса, которую у ничьей занимает цвет владельца; остальное — белое кольцо. */
private const val TieCoreFraction = 0.55f
private const val TieRingColor = android.graphics.Color.WHITE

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

/**
 * Размеры тега в dp от крупного к мелкому для участка радиусом [radius].
 *
 * Последний от шрифта не зависит: карта от него не растёт, и с одними крупными размерами маленькие кланы остались бы
 * без тегов.
 */
internal fun tagFontSizes(radius: Float, fontScale: Float): List<Float> {
    val full = MinTagSize + radius * TagSizePerRadius
    val scale = fontScale.coerceAtMost(MaxTagFontScale)
    val scaled = TagShrinks.map { (full * it).coerceAtLeast(MinTagSize) * scale }.distinct()
    return if (scaled.last() > MinTagSize) scaled + MinTagSize else scaled
}

/** @property tags тег в размерах [tagFontSizes]; пусто, если у участка нет клана. */
internal class TerritoryLook(val territory: MapTerritory, val color: Int, val tags: List<TextLayoutResult>)

/** Тексты тегов измеряются здесь один раз, во всех размерах; отрисовка только выбирает готовый. */
@Composable
internal fun rememberCaptureMapPainter(layout: GlobalMapLayout): CaptureMapPainter {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val base = MaterialTheme.typography.titleLarge
    val tagColor = MaterialTheme.colorScheme.onSurface
    val noColor = MaterialTheme.colorScheme.primary
    val noOwner = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    return remember(layout, measurer, base, tagColor, noColor, noOwner, density) {
        val looks = layout.territories.map { territory ->
            val clan = territory.clan
            val color = if (clan == null) noOwner else parseHexColor(clan.color) ?: noColor
            TerritoryLook(
                territory = territory,
                color = visibleOnDark(color).toArgb(),
                tags = if (clan == null) {
                    emptyList()
                } else {
                    tagFontSizes(territory.radius, density.fontScale).map { value ->
                        val size = with(density) { value.dp.toSp() }
                        val style = base.copy(
                            color = tagColor,
                            fontSize = size,
                            lineHeight = size,
                            fontWeight = FontWeight.Black,
                        )
                        measurer.measure(text = clan.tag, style = style, maxLines = 1, softWrap = false)
                    }
                },
            )
        }
        val outline = Stroke(width = with(density) { TagOutlineWidth.toPx() }, join = StrokeJoin.Round)
        CaptureMapPainter(layout, looks, outline)
    }
}

/**
 * Рисует карту захватов. Кадр обходится без новых объектов: видимые точки каждого вида складываются в один и тот же
 * буфер и уходят на холст одним вызовом. `drawPoints` из Compose вызывает холст отдельно на каждую точку, поэтому холст
 * системный. Экономятся вызовы и запись кадра; сколько операций сделает из них GPU, решает система.
 */
internal class CaptureMapPainter(
    layout: GlobalMapLayout,
    private val looks: List<TerritoryLook>,
    private val tagOutline: Stroke,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val buffer = FloatArray(looks.maxOfOrNull { look -> look.territory.dots.maxOf { it.xy.size } } ?: 0)

    private val tags = TagPlacer(
        layout = layout,
        sizes = looks.map { look ->
            look.tags.takeIf { it.isNotEmpty() }?.let { tags ->
                TagSizes(
                    widths = FloatArray(tags.size) { tags[it].size.width.toFloat() },
                    heights = FloatArray(tags.size) { tags[it].size.height.toFloat() },
                )
            }
        },
    )

    /** Вызывать только в фазе отрисовки: [buffer] и [tags] общие для всех кадров. */
    fun draw(scope: DrawScope, viewport: MapViewport, camera: MapCamera) {
        for (i in looks.indices) drawDots(scope, looks[i], viewport, camera)
        tags.place(viewport, camera)
        for (i in looks.indices) drawTag(scope, i)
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

    private fun drawTag(scope: DrawScope, index: Int) {
        val level = tags.levelOf(index)
        if (level == TagPlacer.Hidden) return
        val tag = looks[index].tags[level]
        val topLeft = Offset(tags.leftOf(index), tags.topOf(index))
        scope.drawText(tag, color = Color.Black, topLeft = topLeft, drawStyle = tagOutline)
        // Fill указан явно: без него краска текста помнит обводку с предыдущего вызова.
        scope.drawText(tag, topLeft = topLeft, drawStyle = Fill)
    }
}
