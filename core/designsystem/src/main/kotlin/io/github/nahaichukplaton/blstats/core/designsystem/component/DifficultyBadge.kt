package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
 * У рейтинговых карт рядом с названием показываются звёзды.
 */
@Composable
fun DifficultyBadge(
    difficulty: MapDifficulty,
    modifier: Modifier = Modifier,
) {
    val color = BlStatsTheme.extendedColors.difficulty(difficulty.difficulty)
    val name = stringResource(difficulty.difficulty.labelRes())
    val stars = difficulty.stars
    val text = if (stars != null) {
        stringResource(R.string.ds_difficulty_with_stars, name, formatDecimal(stars, currentLocale()))
    } else {
        name
    }
    // Значок «★» TalkBack читает как «чёрная звезда», поэтому для него отдельная фраза.
    val spoken = if (stars != null) {
        stringResource(R.string.ds_difficulty_stars_description, name, formatDecimal(stars, currentLocale()))
    } else {
        name
    }
    Text(
        text = text,
        modifier = modifier
            .semantics { contentDescription = spoken }
            .background(color = badgeFill(color), shape = RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}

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
