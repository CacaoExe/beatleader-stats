package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.scores.R

internal const val ScorePlayerTag = "score-player"
internal const val ScorePlayerArrowTag = "score-player-arrow"

private val AvatarSize = 40.dp
private val ArrowSize = 24.dp
private val NameSkeletonWidth = 120.dp
private val NameSkeletonHeight = 16.dp

/**
 * Чей это скор: аватар, флаг, ник и стрелка; нажатие открывает профиль. Пока игрок грузится, на месте строки заглушка
 * той же высоты. Если он не загрузился, строка с подписью «View profile» всё равно открывает профиль.
 */
@Composable
internal fun ScorePlayerRow(player: PlayerState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    when (player) {
        PlayerState.Loading -> PlayerRowSkeleton(modifier)
        is PlayerState.Loaded -> PlayerRow(player.player, onClick, modifier)
        PlayerState.Unavailable -> PlayerRow(player = null, onClick, modifier)
    }
}

@Composable
private fun PlayerRow(player: Player?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val openProfile = stringResource(R.string.score_open_profile)
    val name = player?.let {
        val flag = countryFlagEmoji(it.country)
        if (flag.isEmpty()) it.name else "$flag ${it.name}"
    }
    BlStatsCard(
        onClick = onClick,
        // Действие `null`: подпись дополняет нажатие самой карточки, а не заменяет его.
        modifier = modifier.fillMaxWidth().testTag(ScorePlayerTag).semantics {
            role = Role.Button
            onClick(label = openProfile, action = null)
        },
    ) {
        PlayerRowLayout(
            avatar = {
                PlayerAvatar(
                    avatarUrl = player?.avatarUrl,
                    name = player?.name.orEmpty(),
                    size = AvatarSize,
                    decorative = true,
                )
            },
            name = {
                Text(
                    text = name ?: stringResource(R.string.score_view_profile),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            arrow = {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}

@Composable
private fun PlayerRowSkeleton(modifier: Modifier = Modifier) {
    val shimmer = rememberShimmer()
    val description = stringResource(R.string.score_player_loading)
    BlStatsCard(
        modifier = modifier.fillMaxWidth().testTag(ScorePlayerTag).clearAndSetSemantics {
            contentDescription = description
        },
    ) {
        PlayerRowLayout(
            avatar = { ShimmerBox(modifier = Modifier.size(AvatarSize).clip(CircleShape), shimmer = shimmer) },
            name = {
                // Пустой текст держит высоту настоящего ника при любом шрифте.
                Text(text = "", style = MaterialTheme.typography.titleSmall)
                ShimmerBox(
                    modifier = Modifier.width(NameSkeletonWidth).height(NameSkeletonHeight),
                    shimmer = shimmer,
                )
            },
        )
    }
}

/**
 * Общая раскладка строки и заглушки: из-за неё содержимое ниже не прыгает, когда игрок загрузится. Место стрелки
 * занято и без [arrow], чтобы ширина под ник не менялась.
 */
@Composable
private fun PlayerRowLayout(
    avatar: @Composable () -> Unit,
    name: @Composable () -> Unit,
    arrow: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        avatar()
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { name() }
        Box(modifier = Modifier.size(ArrowSize).testTag(ScorePlayerArrowTag)) { arrow() }
    }
}
