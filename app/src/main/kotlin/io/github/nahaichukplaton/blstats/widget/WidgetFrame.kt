package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** Отступ содержимого от края виджета; тот же в превью и в оценке ширины строки изменений. */
internal val WIDGET_PADDING = 12.dp

/** Отступ у `Tiny` (1x1): число должно быть крупным. */
internal val TINY_PADDING = 6.dp

/** Малый промежуток между элементами строки. */
internal val SMALL_GAP = 6.dp

/** Размеры картинок: одни и те же у виджета (Glance), превью и оценки высоты строк. */
internal val AVATAR_SIZE = 28.dp
internal val COVER_SIZE = 40.dp

/** Вид вёрстки, который выбирает размер виджета. */
enum class WidgetShape {
    /** Совсем маленький: только PP крупно. */
    Tiny,

    /** Широкий и низкий: одна строка (аватар, имя, PP, ранг, недельное изменение, если есть место). */
    Strip,

    /** Столбец строк: шапка, значения, недельные изменения, время обновления, треугольник и последний скор. */
    Regular,
}

internal val TINY_WIDTH = 110.dp
internal val TINY_HEIGHT = 56.dp
internal val STRIP_MAX_HEIGHT = 100.dp
internal const val STRIP_ASPECT = 2.5f

/** Вид по настоящему размеру виджета в dp. */
fun widgetShape(size: DpSize): WidgetShape = when {
    size.width < TINY_WIDTH || size.height < TINY_HEIGHT -> WidgetShape.Tiny
    size.height < STRIP_MAX_HEIGHT && size.width >= size.height * STRIP_ASPECT -> WidgetShape.Strip
    else -> WidgetShape.Regular
}

/** Границы виджета в dp из опций `AppWidgetManager` (`OPTION_APPWIDGET_*`); ноль — системе размер неизвестен. */
data class WidgetBounds(val minWidthDp: Int, val maxWidthDp: Int, val minHeightDp: Int, val maxHeightDp: Int) {
    companion object {
        fun from(options: Bundle) = WidgetBounds(
            minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            maxWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
            minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
            maxHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
        )
    }
}

/**
 * Размер виджета на экране из опций `AppWidgetManager`. С `SizeMode.Exact` `LocalSize` уже настоящий; опции остались
 * для скругления ниже Android 12, которое запекается в битмап. В портрете виджет занимает минимальную ширину и
 * максимальную высоту из опций, в альбомной ориентации наоборот. Нет опций (нули) — [declared].
 */
internal fun actualWidgetSize(bounds: WidgetBounds, landscape: Boolean, declared: DpSize): DpSize {
    val width = if (landscape) bounds.maxWidthDp else bounds.minWidthDp
    val height = if (landscape) bounds.minHeightDp else bounds.maxHeightDp
    return if (width > 0 && height > 0) DpSize(width.dp, height.dp) else declared
}

internal const val VALUE_BASE = 20f
internal const val BODY_BASE = 14f
internal const val CAPTION_BASE = 12f
