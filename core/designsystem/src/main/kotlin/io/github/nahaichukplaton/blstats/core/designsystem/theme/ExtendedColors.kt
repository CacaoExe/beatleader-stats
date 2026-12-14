package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import io.github.nahaichukplaton.blstats.core.model.Difficulty

/**
 * Цвета, которых нет в Material 3: сложности карт и «лучше/хуже».
 *
 * @property positive рост, победа, фулл-комбо.
 * @property negative падение, поражение, промахи.
 */
@Immutable
data class ExtendedColors(
    val easy: Color,
    val normal: Color,
    val hard: Color,
    val expert: Color,
    val expertPlus: Color,
    val positive: Color,
    val negative: Color,
) {
    fun difficulty(difficulty: Difficulty): Color = when (difficulty) {
        Difficulty.Easy -> easy
        Difficulty.Normal -> normal
        Difficulty.Hard -> hard
        Difficulty.Expert -> expert
        Difficulty.ExpertPlus -> expertPlus
    }
}

internal val BlStatsExtendedColors = ExtendedColors(
    easy = Color(0xFF4CD08A),
    normal = Color(0xFF6CBEFF),
    hard = Color(0xFFFF7A61),
    expert = Color(0xFFE44963),
    expertPlus = Color(0xFFA66BEA),
    positive = Color(0xFF6DD58C),
    negative = Color(0xFFFFB4AB),
)

private const val BadgeFillAlpha = 0.2f

/**
 * Непрозрачная заливка значка (сложности, клана). Полупрозрачная легла бы на свечение карточки,
 * и контраст зависел бы от места значка.
 */
internal fun badgeFill(color: Color): Color =
    color.copy(alpha = BadgeFillAlpha).compositeOver(PanelBlack)

internal val LocalExtendedColors = staticCompositionLocalOf { BlStatsExtendedColors }
