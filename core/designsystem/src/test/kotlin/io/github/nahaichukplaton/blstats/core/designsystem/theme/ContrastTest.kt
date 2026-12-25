package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import io.github.nahaichukplaton.blstats.core.designsystem.component.GlowStartEnd
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlateFillAlpha
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Цвет участка фона под затемняющим слоем — так, как его смешивает экран: чёрный с альфой поверх цвета.
 * `lerp` здесь не годится: он смешивает в Oklab и даёт фон темнее настоящего, контраст выходил завышенным.
 */
internal fun Color.underBackgroundScrim(): Color = Color.Black.copy(alpha = BackgroundScrimAlpha).compositeOver(this)

/** Начало ника в строке игрока: поле 12 dp, аватар 56 dp, зазор 12 dp. */
private const val NameStartDp = 80f
private const val WideCardDp = 900f

class ContrastTest {
    private val palettes = AllPalettes

    @Test
    fun textIsReadableOnCardGlowAndPlates() = forEachPalette { palette ->
        val scheme = palette.colorScheme
        // surfaceContainerHigh — подложка выпадающего меню.
        val backgrounds = listOf(
            palette.cardGlowStart,
            palette.cardGlowEnd,
            scheme.surfaceContainer,
            scheme.surfaceContainerHigh,
            PanelBlack,
        )
        val texts = listOf(scheme.onSurface, scheme.onSurfaceVariant)
        for (bg in backgrounds) for (text in texts) {
            assertTrue(contrastRatio(text, bg) >= 4.5f, "$text on $bg")
        }
    }

    /** Белый текст главной кнопки: края заливки и её середина. */
    @Test
    fun whiteTextIsReadableAcrossThePrimaryButton() = forEachPalette { palette ->
        val middle = lerp(palette.buttonFillStart, palette.buttonFillEnd, 0.5f)
        listOf(palette.buttonFillStart, middle, palette.buttonFillEnd).forEach {
            assertTrue(contrastRatio(Color.White, it) >= 4.5f, "white on $it")
        }
    }

    /** Чёрной панели нет: заголовки, пустые состояния и настройки лежат прямо на затемнённом фоне. */
    @Test
    fun textAndAccentsAreReadableOnTheDarkenedBackground() = forEachPalette { palette ->
        val scheme = palette.colorScheme
        val texts = mapOf(
            "onSurface" to scheme.onSurface,
            "onSurfaceVariant" to scheme.onSurfaceVariant,
            "primary" to scheme.primary,
            "error" to scheme.error,
        )
        for (spot in palette.backgroundBrightSpots) for ((name, text) in texts) {
            val background = spot.underBackgroundScrim()
            assertTrue(contrastRatio(text, background) >= 4.5f, "$name ($text) on $background")
        }
    }

    /** Обычная карточка полупрозрачна: текст на ней лежит на фоне, поверх которого заливка карточки. */
    @Test
    fun textIsReadableOnThePlainCardOverTheBackground() = forEachPalette { palette ->
        val scheme = palette.colorScheme
        val fills = listOf(palette.buttonFillStart, palette.buttonFillEnd).map { it.copy(alpha = PlateFillAlpha) }
        val texts = mapOf("onSurface" to scheme.onSurface, "onSurfaceVariant" to scheme.onSurfaceVariant)
        for (spot in palette.backgroundBrightSpots) for ((name, text) in texts) {
            for (fill in fills) {
                val card = fill.compositeOver(spot.underBackgroundScrim())
                val ratio = contrastRatio(text, card)
                assertTrue(ratio >= 4.5f, "$name ($text) on card $card over $spot: $ratio")
            }
        }
    }

    /** Цветные числа карточки скора (PP, FC, ошибки) лежат на той же полупрозрачной плашке. */
    @Test
    fun colouredNumbersAreReadableOnThePlainCardOverTheBackground() = forEachPalette { palette ->
        val fills = listOf(palette.buttonFillStart, palette.buttonFillEnd).map { it.copy(alpha = PlateFillAlpha) }
        val numbers = mapOf(
            "primary" to palette.colorScheme.primary,
            "positive" to BlStatsExtendedColors.positive,
            "negative" to BlStatsExtendedColors.negative,
        )
        for (spot in palette.backgroundBrightSpots) for ((name, colour) in numbers) {
            for (fill in fills) {
                val card = fill.compositeOver(spot.underBackgroundScrim())
                val ratio = contrastRatio(colour, card)
                assertTrue(ratio >= 4.5f, "$name ($colour) on card $card over $spot: $ratio")
            }
        }
    }

    @Test
    fun accentsAreReadableOnBlack() = forEachPalette { palette ->
        listOf(palette.accentStart, palette.accentEnd, palette.colorScheme.tertiary).forEach {
            assertTrue(contrastRatio(it, PanelBlack) >= 4.5f, "$it on $PanelBlack")
        }
    }

    /** Акценты и цвета «лучше/хуже» читаются и на правом крае свечения карточки `glow`. */
    @Test
    fun colouredNumbersAreReadableOnTheCardGlowEdge() = forEachPalette { palette ->
        val numbers = mapOf(
            "primary" to palette.colorScheme.primary,
            "positive" to BlStatsExtendedColors.positive,
            "negative" to BlStatsExtendedColors.negative,
        )
        numbers.forEach { (name, colour) ->
            assertTrue(
                contrastRatio(colour, palette.cardGlowEnd) >= 4.5f,
                "$name ($colour) on ${palette.cardGlowEnd}",
            )
        }
    }

    /**
     * Ник цвета primary в строке игрока: левее его начала свечение ярче, но там аватар. Чем шире карточка, тем ближе
     * начало ника к краю, поэтому проверяется широкая (телефон в альбомной ориентации).
     */
    @Test
    fun accentNameIsReadableOnTheCardGlowNextToTheAvatar() = forEachPalette { palette ->
        val glow = 1f - NameStartDp / WideCardDp / GlowStartEnd
        val background = palette.cardGlowStart.copy(alpha = glow).compositeOver(PanelBlack)
        val ratio = contrastRatio(palette.colorScheme.primary, background)
        assertTrue(ratio >= 4.5f, "primary on $background: $ratio")
    }

    /** Значок сложности: цвет сложности как текст на непрозрачной заливке того же цвета. */
    @Test
    fun difficultyTextIsReadableOnTheBadgeFill() {
        Difficulty.entries.forEach { difficulty ->
            val colour = BlStatsExtendedColors.difficulty(difficulty)
            val fill = badgeFill(colour)
            assertTrue(contrastRatio(colour, fill) >= 4.5f, "$difficulty ($colour) on $fill")
        }
    }

    @Test
    fun contrastOfBlackAndWhiteIs21() {
        assertEquals(21f, contrastRatio(Color.White, Color.Black), 0.01f)
    }

    private fun forEachPalette(check: (BlStatsPalette) -> Unit) = palettes.forEach(check)
}
