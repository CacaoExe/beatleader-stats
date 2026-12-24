package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty

private const val TitleWidthFraction = 0.7f
private const val ValuesWidthFraction = 0.45f

internal val AvatarSize = 48.dp
internal val CoverSize = 56.dp

/** По значку этой сложности заглушка карты узнаёт его размер. */
private val TypicalDifficulty =
    MapDifficulty(difficulty = Difficulty.ExpertPlus, mode = "Standard", stars = 10.0, ranked = true)

/** Картинка слева и строки справа; раскладка общая для строк и их заглушек. */
@Composable
internal fun RowContent(image: @Composable () -> Unit, lines: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        image()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { lines() }
    }
}

/** Заглушка [MemberRow] той же высоты: `ScoreCardSkeleton` выше, и строки сдвигались бы после загрузки. */
@Composable
internal fun MemberRowSkeleton(shimmer: Shimmer) {
    BlStatsCard(glow = true) {
        RowContent(
            image = { ShimmerBox(modifier = Modifier.size(AvatarSize).clip(CircleShape), shimmer = shimmer) },
            lines = {
                LineSkeleton(shimmer, MaterialTheme.typography.titleMedium, TitleWidthFraction)
                LineSkeleton(shimmer, MaterialTheme.typography.bodyMedium, ValuesWidthFraction)
            },
        )
    }
}

/** Заглушка [ClanMapRow] той же высоты. */
@Composable
internal fun MapRowSkeleton(shimmer: Shimmer) {
    BlStatsCard {
        RowContent(
            image = { ShimmerBox(modifier = Modifier.size(CoverSize), shimmer = shimmer) },
            lines = {
                LineSkeleton(shimmer, MaterialTheme.typography.titleSmall, TitleWidthFraction)
                SizedPlaceholder(shimmer = shimmer) { DifficultyBadge(difficulty = TypicalDifficulty) }
                LineSkeleton(shimmer, MaterialTheme.typography.labelMedium, ValuesWidthFraction)
            },
        )
    }
}

@Composable
private fun LineSkeleton(shimmer: Shimmer, style: TextStyle, widthFraction: Float) {
    SizedPlaceholder(shimmer = shimmer, modifier = Modifier.fillMaxWidth(widthFraction), inset = 2.dp) {
        Text(text = " ", style = style)
    }
}
