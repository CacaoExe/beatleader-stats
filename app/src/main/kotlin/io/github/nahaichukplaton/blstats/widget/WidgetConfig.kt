package io.github.nahaichukplaton.blstats.widget

import kotlinx.serialization.Serializable

/** Фон виджета. */
enum class WidgetBackground {
    /** Градиент из палитры выбранной темы приложения. */
    AppTheme,

    /** Тёмная поверхность приложения. */
    Dark,

    /** Без фона; цвет текста задаёт [WidgetTransparentText]. */
    Transparent,

    /** Динамические цвета системы (Android 12+, ниже работает как [Dark]). */
    MaterialYou,
}

/** Цвет текста на прозрачном фоне: светлый для тёмных обоев, тёмный для светлых. */
enum class WidgetTransparentText { Light, Dark }

enum class WidgetAlignment { Start, Center, End }

private const val SMALL_SCALE = 0.85f
private const val LARGE_SCALE = 1.2f

/** Размер текста: множитель к базовым размерам. */
enum class WidgetTextSize(val scale: Float) {
    Small(SMALL_SCALE),
    Medium(1f),
    Large(LARGE_SCALE),
}

/** Как стоят PP и ранг. */
enum class WidgetArrangement { SideBySide, Stacked }

enum class WidgetTapAction { OpenApp, OpenProfile, OpenLastScore }

/**
 * Настройки одного виджета. Хранится по `appWidgetId` (см. [WidgetConfigStore]).
 *
 * @property playerId чей профиль показывать; `null` — «мой профиль».
 * @property backgroundOpacity непрозрачность фона от 0 до 1; у [WidgetBackground.Transparent] не используется.
 * @property transparentText цвет текста при [WidgetBackground.Transparent]; на других фонах не используется.
 */
@Serializable
data class WidgetConfig(
    val playerId: String? = null,
    val background: WidgetBackground = WidgetBackground.AppTheme,
    val backgroundOpacity: Float = DEFAULT_OPACITY,
    val transparentText: WidgetTransparentText = WidgetTransparentText.Light,
    val alignment: WidgetAlignment = WidgetAlignment.Start,
    val textSize: WidgetTextSize = WidgetTextSize.Medium,
    val arrangement: WidgetArrangement = WidgetArrangement.SideBySide,
    val showAvatar: Boolean = true,
    val showName: Boolean = true,
    val showCountry: Boolean = true,
    val showWeeklyChange: Boolean = true,
    val showSkillTriangle: Boolean = false,
    val showLastScore: Boolean = false,
    val showUpdatedAt: Boolean = true,
    val tapAction: WidgetTapAction = WidgetTapAction.OpenApp,
) {
    /** Значения из хранилища приводятся к допустимым: непрозрачность из файла может выйти за 0..1. */
    fun sanitized(): WidgetConfig = copy(
        playerId = playerId?.trim()?.takeIf { it.isNotEmpty() },
        backgroundOpacity = backgroundOpacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: DEFAULT_OPACITY,
    )

    companion object {
        const val DEFAULT_OPACITY = 0.92f
    }
}
