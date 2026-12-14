package io.github.nahaichukplaton.blstats.widget

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.DpSize
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette

/** Цвета текста виджета. */
data class WidgetColors(
    val text: Color,
    val muted: Color,
    val accent: Color,
    val up: Color,
    val down: Color,
)

/** Что лежит под содержимым виджета. */
sealed interface WidgetBackdrop {
    /** Диагональный градиент из палитры с непрозрачностью [alpha]. */
    data class Gradient(val start: Color, val end: Color, val alpha: Float) : WidgetBackdrop

    data class Solid(val color: Color) : WidgetBackdrop

    data object None : WidgetBackdrop
}

private val LightText = WidgetColors(
    text = Color.White,
    muted = Color(0xFFE0E0E0),
    accent = Color.White,
    up = Color(0xFF8CFF9A),
    down = Color(0xFFFF8C8C),
)

// Для светлых обоев: рост и падение темнее, чем у светлого набора, чтобы читаться на белом.
private val DarkText = WidgetColors(
    text = Color(0xFF111111),
    muted = Color(0xFF424242),
    accent = Color(0xFF111111),
    up = Color(0xFF1B6E2A),
    down = Color(0xFFB3261E),
)

private val DarkWallpaper = listOf(Color(0xFF3A4A6B), Color(0xFF6B3A5B), Color(0xFF2A5B4A))
private val LightWallpaper = listOf(Color(0xFFE8EEF7), Color(0xFFF6E6EF), Color(0xFFE4F3EB))

/** Условные обои за превью в экране настройки: тёмные для светлого текста, светлые для тёмного. */
fun previewWallpaper(appearance: WidgetAppearance): List<Color> =
    if (appearance.background == WidgetBackground.Transparent &&
        appearance.transparentText == WidgetTransparentText.Dark
    ) {
        LightWallpaper
    } else {
        DarkWallpaper
    }

/** Без динамических цветов (Android 11 и ниже) «Material You» выглядит как тёмный фон: [dynamic] — `null`. */
private fun WidgetAppearance.effectiveBackground(dynamic: ColorScheme?): WidgetBackground =
    if (background == WidgetBackground.MaterialYou && dynamic == null) WidgetBackground.Dark else background

/** Цвета текста под выбранный фон. Акценты берутся из палитры, у «Material You» и «Прозрачного» свои. */
fun widgetColors(appearance: WidgetAppearance, palette: BlStatsPalette, dynamic: ColorScheme?): WidgetColors {
    val scheme = palette.colorScheme
    return when (appearance.effectiveBackground(dynamic)) {
        WidgetBackground.Transparent -> when (appearance.transparentText) {
            WidgetTransparentText.Light -> LightText
            WidgetTransparentText.Dark -> DarkText
        }
        WidgetBackground.MaterialYou -> checkNotNull(dynamic).let {
            WidgetColors(
                text = it.onSurface,
                muted = it.onSurfaceVariant,
                accent = it.primary,
                up = it.primary,
                down = it.error,
            )
        }
        else -> WidgetColors(
            text = scheme.onSurface,
            muted = scheme.onSurfaceVariant,
            accent = scheme.primary,
            up = scheme.primary,
            down = scheme.error,
        )
    }
}

/** Фон под выбранный вид. [WidgetAppearance.backgroundOpacity] применяется ко всем, кроме прозрачного. */
fun widgetBackdrop(appearance: WidgetAppearance, palette: BlStatsPalette, dynamic: ColorScheme?): WidgetBackdrop {
    val alpha = appearance.backgroundOpacity.coerceIn(0f, 1f)
    val scheme = palette.colorScheme
    return when (appearance.effectiveBackground(dynamic)) {
        WidgetBackground.AppTheme -> WidgetBackdrop.Gradient(
            start = lerp(scheme.surface, palette.buttonFillStart, GRADIENT_MIX),
            end = lerp(scheme.surface, palette.buttonFillEnd, GRADIENT_MIX),
            alpha = alpha,
        )
        WidgetBackground.Dark -> WidgetBackdrop.Solid(scheme.surfaceContainer.copy(alpha = alpha))
        WidgetBackground.MaterialYou -> WidgetBackdrop.Solid(checkNotNull(dynamic).surface.copy(alpha = alpha))
        WidgetBackground.Transparent -> WidgetBackdrop.None
    }
}

private const val GRADIENT_MIX = 0.8f

/** Угол скругления фона в dp: круглые формы кнопок дают круглый виджет, угловые — почти прямой. */
fun widgetCornerDp(shape: ButtonShapeChoice): Int = when (shape) {
    ButtonShapeChoice.Rounded -> ROUNDED_CORNER
    ButtonShapeChoice.Pill -> PILL_CORNER
    ButtonShapeChoice.Skewed -> ANGULAR_CORNER
    ButtonShapeChoice.Chamfer -> ANGULAR_CORNER
}

private const val ROUNDED_CORNER = 20
private const val PILL_CORNER = 28
private const val ANGULAR_CORNER = 6

/** Доля меньшей стороны виджета, больше которой угол не скругляется: иначе малый виджет становится таблеткой. */
private const val MAX_CORNER_FRACTION = 0.25f

/** [cornerDp] формы кнопок, но не больше четверти меньшей стороны виджета [size]. */
fun cappedCornerDp(cornerDp: Int, size: DpSize): Int =
    minOf(cornerDp.toFloat(), minOf(size.width.value, size.height.value) * MAX_CORNER_FRACTION).toInt()
