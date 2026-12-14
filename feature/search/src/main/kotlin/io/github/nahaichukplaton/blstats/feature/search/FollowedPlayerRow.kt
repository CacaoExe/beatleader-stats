package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer

/**
 * Строка игрока из подписок: аватар, ник и пометка о взаимной подписке.
 * Страны, ранга и PP здесь нет — API их в этом списке не отдаёт.
 */
@Composable
internal fun FollowedPlayerRow(
    player: FollowedPlayer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BlStatsCard(onClick = onClick, modifier = modifier, glow = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayerAvatar(
                avatarUrl = player.avatarUrl,
                name = player.name,
                size = PlayerRowAvatarSize,
                decorative = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (player.mutual) {
                    Text(
                        text = stringResource(R.string.search_following_mutual),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun FollowedPlayerRowPreview() {
    BlStatsTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PreviewPlayers.following.forEach { player ->
                    FollowedPlayerRow(player = player, onClick = {})
                }
            }
        }
    }
}
