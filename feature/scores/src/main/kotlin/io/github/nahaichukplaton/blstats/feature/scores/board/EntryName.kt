package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Флаг и ник, у моей строки ещё «You»: не помещается рядом — уходит под ник, а не сокращает его. Цвет обычный, а не
 * акцент: на заливке моей строки акцент даёт контраст ниже 4,5:1.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EntryName(player: Player, mine: Boolean) {
    val flag = countryFlagEmoji(player.country)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (flag.isEmpty()) player.name else "$flag ${player.name}",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (mine) {
            Text(
                text = stringResource(DsR.string.ds_you),
                style = MaterialTheme.typography.labelMedium,
                softWrap = false,
            )
        }
    }
}
