package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.annotation.DrawableRes
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.nahaichukplaton.blstats.core.designsystem.R

/**
 * Фон экрана: картинка или градиент (вертикальный, диагональный, радиальный).
 * Затемняющий слой поверх него общий для всех палитр.
 */
sealed interface PaletteBackground {
    data class Image(@DrawableRes val resId: Int) : PaletteBackground

    data class VerticalGradient(val colors: List<Color>) : PaletteBackground

    /** Из верхнего левого угла в нижний правый. */
    data class DiagonalGradient(val colors: List<Color>) : PaletteBackground

    /** Свечение с центром сверху посередине, радиус равен большей стороне экрана. */
    data class RadialGlow(val colors: List<Color>) : PaletteBackground
}

/**
 * Всё, что отличает одну тему приложения от другой: цвета Material, акценты, свечение карточек,
 * заливка кнопок и фон. Компоненты дизайн-системы читают палитру через
 * [BlStatsTheme.palette].
 *
 * @param accentStart начало градиента рамок карточек, меню и кнопок
 * @param accentEnd конец градиента рамок
 * @param buttonFillStart начало заливки главной кнопки
 * @param buttonFillEnd конец заливки главной кнопки
 * @param backgroundBrightSpots самые яркие участки фона под затемнением, по ним `ContrastTest` проверяет текст
 */
// Палитра — набор значений темы, группировать поля в подобъекты нет смысла.
@Suppress("LongParameterList")
@Immutable
class BlStatsPalette(
    val colorScheme: ColorScheme,
    val accentStart: Color,
    val accentEnd: Color,
    val cardGlowStart: Color,
    val cardGlowEnd: Color,
    val buttonFillStart: Color,
    val buttonFillEnd: Color,
    val background: PaletteBackground,
    internal val backgroundBrightSpots: List<Color>,
)

/** Исходная тема: красно-синие неоновые сабли на градиенте `bg_glow`. */
val SaberPalette: BlStatsPalette = BlStatsPalette(
    colorScheme = SaberColorScheme,
    accentStart = SaberRed,
    accentEnd = SaberBlue,
    cardGlowStart = CardGlowRed,
    cardGlowEnd = CardGlowBlue,
    buttonFillStart = ButtonGlowRed,
    buttonFillEnd = ButtonGlowBlue,
    background = PaletteBackground.Image(R.drawable.bg_glow),
    backgroundBrightSpots = BackgroundBrightSpots,
)

internal val LocalBlStatsPalette = staticCompositionLocalOf { SaberPalette }

private val DuskPurple = Color(0xFF7B2CBF)
private val DuskOrange = Color(0xFFFF7A1A)
private val DuskPink = Color(0xFFFF7EB6)

/** Поверхности те же, что у Saber; акценты оранжевый, фиолетовый и розовый. */
private val DuskColorScheme = SaberColorScheme.copy(
    // Светлее оранжевого акцента: цифры цвета primary на плашке должны давать 4.5:1.
    primary = Color(0xFFFFA66E),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF5C2A06),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFC08CFF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF3D1466),
    onSecondaryContainer = Color(0xFFEBDCFF),
    tertiary = DuskPink,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF5C1236),
    onTertiaryContainer = Color(0xFFFFD8E8),
    // copy() оставил бы surfaceTint от Saber, а darkColorScheme берёт его из primary.
    surfaceTint = Color(0xFFFFA66E),
)

private val DuskBackgroundColors = listOf(DuskPurple, DuskOrange)

/** Вторая тема: оранжево-фиолетовые закатные цвета, вертикальный градиент вместо картинки. */
val DuskPalette: BlStatsPalette = BlStatsPalette(
    colorScheme = DuskColorScheme,
    accentStart = DuskOrange,
    accentEnd = Color(0xFFB57BFF),
    cardGlowStart = Color(0xFF4A1580),
    cardGlowEnd = Color(0xFF4A1F00),
    buttonFillStart = Color(0xFF7B2CBF),
    buttonFillEnd = Color(0xFFB8470A),
    background = PaletteBackground.VerticalGradient(DuskBackgroundColors),
    backgroundBrightSpots = DuskBackgroundColors,
)

/** Поверхности те же, что у Saber; акценты лаймовый и бирюзовый. */
private val ToxicColorScheme = SaberColorScheme.copy(
    primary = Color(0xFF9CF06B),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF244D00),
    onPrimaryContainer = Color(0xFFD8FFC0),
    secondary = Color(0xFF5CE6D0),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF00403A),
    onSecondaryContainer = Color(0xFFC0FFF4),
    tertiary = Color(0xFFD4FF7A),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF3D4D00),
    onTertiaryContainer = Color(0xFFF0FFC0),
    // copy() оставил бы surfaceTint от Saber, а darkColorScheme берёт его из primary.
    surfaceTint = Color(0xFF9CF06B),
)

private val ToxicBackgroundColors = listOf(Color(0xFF4C8A00), Color(0xFF00897B))

/** Третья тема: зелёно-бирюзовая, диагональный градиент. */
val ToxicPalette: BlStatsPalette = BlStatsPalette(
    colorScheme = ToxicColorScheme,
    accentStart = Color(0xFFB6FF3B),
    accentEnd = Color(0xFF2EE6C5),
    cardGlowStart = Color(0xFF1F4D00),
    cardGlowEnd = Color(0xFF003D36),
    buttonFillStart = Color(0xFF2E7D32),
    buttonFillEnd = Color(0xFF00695C),
    background = PaletteBackground.DiagonalGradient(ToxicBackgroundColors),
    backgroundBrightSpots = ToxicBackgroundColors,
)

/** Поверхности те же, что у Saber; акценты розовый и сиреневый. */
private val SakuraColorScheme = SaberColorScheme.copy(
    primary = Color(0xFFFF8FC2),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF5C1236),
    onPrimaryContainer = Color(0xFFFFD8E8),
    secondary = Color(0xFFCBB0FF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF3D1466),
    onSecondaryContainer = Color(0xFFEBDCFF),
    tertiary = Color(0xFFFFC1DD),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF5C2A44),
    onTertiaryContainer = Color(0xFFFFE0EE),
    // copy() оставил бы surfaceTint от Saber, а darkColorScheme берёт его из primary.
    surfaceTint = Color(0xFFFF8FC2),
)

private val SakuraBackgroundColors = listOf(Color(0xFFE0428A), Color(0xFF3B1C6E))

/** Четвёртая тема: розово-сиреневая, радиальное свечение сверху по центру. */
val SakuraPalette: BlStatsPalette = BlStatsPalette(
    colorScheme = SakuraColorScheme,
    accentStart = Color(0xFFFF7EB6),
    accentEnd = Color(0xFFC9A2FF),
    cardGlowStart = Color(0xFF5C1236),
    cardGlowEnd = Color(0xFF3D1466),
    buttonFillStart = Color(0xFFB0306A),
    buttonFillEnd = Color(0xFF6A3FB5),
    background = PaletteBackground.RadialGlow(SakuraBackgroundColors),
    backgroundBrightSpots = SakuraBackgroundColors,
)

val AllPalettes: List<BlStatsPalette> = listOf(SaberPalette, DuskPalette, ToxicPalette, SakuraPalette)
