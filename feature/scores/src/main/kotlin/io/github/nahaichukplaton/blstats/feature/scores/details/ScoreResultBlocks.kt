package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsHalvesArrangement
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers

internal const val ScoreHeroTag = "scoreHero"
internal const val ScoreSummaryTag = "scoreSummary"
internal const val ScoreDetailsCardTag = "scoreDetailsCard"
internal const val ScoreMistakesTag = "scoreMistakes"

/**
 * Главный блок: точность и PP (только у рейтинговых) одним стилем, PP начинается за серединой строки.
 * Значение шире половины сдвигается к точности, а если вдвоём они не помещаются, PP целиком уходит
 * ниже; без PP точность одна, тем же размером.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScoreHero(tiles: List<TileData>) {
    BlStatsCard(modifier = Modifier.fillMaxWidth().testTag(ScoreHeroTag)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = BlStatsHalvesArrangement(spacing = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 2,
        ) {
            tiles.forEach { tile ->
                Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        text = tile.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = tile.value, style = MaterialTheme.typography.displaySmall.tabularNumbers())
                }
            }
        }
    }
}

/** Три коротких показателя под главным блоком: значение над подписью, переносятся на крупном шрифте. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScoreSummaryRow(tiles: List<TileData>) {
    val positive = BlStatsTheme.extendedColors.positive
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag(ScoreSummaryTag),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tiles.forEach { tile ->
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = tile.value, style = MaterialTheme.typography.titleMedium.tabularNumbers())
                    tile.note?.let { note ->
                        Text(text = note, style = MaterialTheme.typography.labelMedium, color = positive)
                    }
                }
                Text(
                    text = tile.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
