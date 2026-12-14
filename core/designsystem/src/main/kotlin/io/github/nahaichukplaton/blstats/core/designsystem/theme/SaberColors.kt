package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Цвета макета «Beat Saber»: края карточек и неон сабель. Фон экрана — картинка `bg_glow`.

/**
 * Чёрный слой поверх фоновой картинки: 0 — картинка как есть, 1 — чёрный экран.
 * Текст лежит прямо на фоне, поэтому значение проверяется в `ContrastTest`.
 */
internal const val BackgroundScrimAlpha = 0.6f

/**
 * Самые яркие участки фоновой картинки `bg_glow`, взяты на глаз с запасом по яркости:
 * красный угол, малиновый, фиолетовый, синий и бирюзовый низ. При замене картинки обновить.
 */
internal val BackgroundBrightSpots = listOf(
    Color(0xFFB00010),
    Color(0xFF9A0060),
    Color(0xFF780090),
    Color(0xFF1020A0),
    Color(0xFF004060),
)

/** Чёрная основа карточки уровня. */
internal val PanelBlack = Color(0xFF000000)
internal val CardGlowRed = Color(0xFF7A0000)
internal val CardGlowBlue = Color(0xFF000090)

/** Заливка главной кнопки: темнее неона сабель, чтобы белый текст читался по всей ширине. */
internal val ButtonGlowRed = Color(0xFFB01030)
internal val ButtonGlowBlue = Color(0xFF1548C8)
internal val SaberRed = Color(0xFFFF4D4D)
internal val SaberBlue = Color(0xFF4DA6FF)
internal val SaberPurple = Color(0xFFC58CFF)

/** Смещение из формулы WCAG: отношение (L1 + 0.05) / (L2 + 0.05). */
private const val WcagLuminanceOffset = 0.05f

/** Контрастность по WCAG: от 1 (одинаковые цвета) до 21 (чёрный на белом). */
internal fun contrastRatio(foreground: Color, background: Color): Float {
    val first = foreground.luminance()
    val second = background.luminance()
    val lighter = maxOf(first, second)
    val darker = minOf(first, second)
    return (lighter + WcagLuminanceOffset) / (darker + WcagLuminanceOffset)
}
