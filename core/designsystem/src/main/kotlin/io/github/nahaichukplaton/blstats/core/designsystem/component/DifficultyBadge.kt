package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.badgeFill
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty

private val BadgeHorizontalPadding = 8.dp

/** Название сложности. */
@StringRes
fun Difficulty.labelRes(): Int = when (this) {
    Difficulty.Easy -> R.string.ds_difficulty_easy
    Difficulty.Normal -> R.string.ds_difficulty_normal
    Difficulty.Hard -> R.string.ds_difficulty_hard
    Difficulty.Expert -> R.string.ds_difficulty_expert
    Difficulty.ExpertPlus -> R.string.ds_difficulty_expert_plus
}

/**
 * Тихая плашка сложности: текст в её цвете на тёмной заливке того же цвета.
 * У рейтинговых карт рядом с названием показываются звёзды; если им не хватает ширины (узкий экран, крупный шрифт),
 * они целиком уходят на вторую строку.
 */
@Composable
fun DifficultyBadge(
    difficulty: MapDifficulty,
    modifier: Modifier = Modifier,
) {
    val color = BlStatsTheme.extendedColors.difficulty(difficulty.difficulty)
    val name = stringResource(difficulty.difficulty.labelRes())
    val stars = difficulty.stars
    // Значок «★» TalkBack читает как «чёрная звезда», поэтому для него отдельная фраза.
    val spoken = if (stars != null) {
        stringResource(R.string.ds_difficulty_stars_description, name, formatDecimal(stars, currentLocale()))
    } else {
        name
    }
    if (stars == null) {
        BadgeText(shown = name, text = name, spoken = spoken, color = color, modifier = modifier)
        return
    }
    val starsValue = formatDecimal(stars, currentLocale())
    val oneLine = stringResource(R.string.ds_difficulty_with_stars, name, starsValue)
    val twoLines = stringResource(R.string.ds_difficulty_with_stars_two_lines, name, starsValue)
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val style = badgeTextStyle()
    BoxWithConstraints(modifier = modifier) {
        val padding = with(LocalDensity.current) { BadgeHorizontalPadding.roundToPx() * 2 }
        val needed = measurer.measure(oneLine, style, softWrap = false).size.width + padding
        val shown = if (needed <= constraints.maxWidth) oneLine else twoLines
        BadgeText(shown = shown, text = oneLine, spoken = spoken, color = color)
    }
}

/** @param text текст для семантики: не зависит от того, как значок разбит на строки ([shown]). */
@Composable
private fun BadgeText(shown: String, text: String, spoken: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = shown,
        modifier = modifier
            .semantics {
                contentDescription = spoken
                this.text = AnnotatedString(text)
            }
            .background(color = badgeFill(color), shape = RoundedCornerShape(6.dp))
            .padding(horizontal = BadgeHorizontalPadding, vertical = 2.dp),
        color = color,
        style = badgeTextStyle(),
        softWrap = false,
    )
}

/** Общий для показа и замера: ширина строки зависит и от насыщенности. */
@Composable
private fun badgeTextStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.tabularNumbers().copy(fontWeight = FontWeight.Medium)

@Preview
@Composable
private fun DifficultyBadgePreview() {
    BlStatsTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Difficulty.entries.forEach { difficulty ->
                    DifficultyBadge(
                        difficulty = MapDifficulty(
                            difficulty = difficulty,
                            mode = "Standard",
                            stars = if (difficulty == Difficulty.Easy) null else difficulty.apiValue + 0.42,
                            ranked = difficulty != Difficulty.Easy,
                        ),
                    )
                }
            }
        }
    }
}
