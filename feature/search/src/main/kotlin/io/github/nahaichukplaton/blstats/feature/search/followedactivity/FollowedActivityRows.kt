package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCard
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.relativeTimeText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.search.PlayerRowAvatarSize
import io.github.nahaichukplaton.blstats.feature.search.PlayerTitle
import io.github.nahaichukplaton.blstats.feature.search.R
import java.time.Instant
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private val AuthorAvatarSize = 24.dp

/** Минимальная нажимаемая высота заголовка автора. */
private val FeedHeaderMinHeight = 48.dp

/** Колонка номера места: не уже этого, при крупном шрифте или трёх цифрах растёт, номер не обрезается. */
private val PlaceMinWidth = 22.dp

/** Зазор между номером места и аватаром. */
private val PlaceToAvatarGap = 12.dp

/** Заголовок группы: аватар, ник автора и время его самого свежего скора в группе. */
@Composable
internal fun FeedHeader(
    header: FeedEntry.Header,
    now: Instant,
    onPlayerClick: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Высота стоит до clickable, иначе минимум 48dp стал бы отступом снаружи, а не нажимаемой областью.
    // Содержимое прижато к низу: заголовок относится к карточке под ним, а не к группе выше.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FeedHeaderMinHeight)
            .clickable(role = Role.Button) { onPlayerClick(header.player.id) },
        contentAlignment = Alignment.BottomStart,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerAvatar(
                avatarUrl = header.player.avatarUrl,
                name = header.player.name,
                size = AuthorAvatarSize,
                decorative = true,
            )
            Text(
                text = header.player.name,
                modifier = Modifier.weight(weight = 1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.followed_author_time, relativeTimeText(header.postedAt, now)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Карточка скора; у второй и следующих в группе над ней мелкая подпись со временем. */
@Composable
internal fun FeedCard(
    card: FeedEntry.Card,
    now: Instant,
    onScoreClick: (scoreId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (card.showTime) {
            Text(
                text = relativeTimeText(card.item.score.postedAt, now),
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        ScoreCard(score = card.item.score, onClick = { onScoreClick(card.item.score.id) })
    }
}

/** Строка рейтинга: место в списке, аватар, ник со страной и кланами, глобальный ранг и PP. */
@Composable
internal fun RankingRow(
    player: Player,
    place: Int,
    isOwner: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BlStatsCard(onClick = onClick, modifier = modifier, glow = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Центрирует Box, а не textAlign: при softWrap = false выравнивание растягивает абзац на всю ширину.
            Box(modifier = Modifier.widthIn(min = PlaceMinWidth), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.followed_place, place),
                    style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            PlayerAvatar(
                avatarUrl = player.avatarUrl,
                name = player.name,
                size = PlayerRowAvatarSize,
                decorative = true,
                modifier = Modifier.padding(start = PlaceToAvatarGap),
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayerTitle(
                    player = player,
                    nameColor = if (isOwner) MaterialTheme.colorScheme.primary else Color.Unspecified,
                    compact = true,
                )
                val locale = currentLocale()
                Text(
                    text = stringResource(
                        R.string.search_player_summary,
                        formatCount(player.rank, locale),
                        formatDecimal(player.pp, locale),
                    ),
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (isOwner) {
                    Text(
                        text = stringResource(DsR.string.ds_you),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
