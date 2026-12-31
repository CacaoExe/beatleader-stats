package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.LineSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.component.SizedPlaceholder
import io.github.nahaichukplaton.blstats.feature.maps.map.StackedFontScale
import java.time.Instant
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Тег для тестов: столбец текста в строке и в её заглушке. */
internal const val RowLinesTag = "event-row-lines"

private const val TitleWidthFraction = 0.7f
private const val ValueWidthFraction = 0.45f
private val CoverSize = 64.dp
private val AvatarSize = 40.dp
private val PlaceMinWidth = 32.dp

/** На крупном шрифте в строку помещается одно слово: там текст не обрезаем, строка растёт. */
@Composable
private fun maxLines(regular: Int): Int =
    if (LocalDensity.current.fontScale >= StackedFontScale) Int.MAX_VALUE else regular

/** Событие в списке: картинка, название, дата окончания, число участников и лидер. */
@Composable
internal fun EventRow(event: BeatLeaderEvent, now: Instant, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    BlStatsCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        RowLayout(
            image = {
                MapCover(coverUrl = event.imageUrl, mapName = event.name, size = CoverSize, decorative = true)
            },
            trailing = {
                Icon(painter = painterResource(R.drawable.ic_maps_chevron), contentDescription = null, tint = secondary)
            },
        ) {
            Text(
                text = event.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = maxLines(regular = 2),
                overflow = TextOverflow.Ellipsis,
            )
            event.endsAt?.let {
                Text(text = eventDateText(it, now), style = MaterialTheme.typography.bodySmall, color = secondary)
            }
            val leader = event.leader
            // Бывает лидер при нуле участников: рядом с его именем ноль выглядел бы ошибкой.
            if (event.playerCount > 0 || leader == null) {
                Text(
                    text = playersText(event.playerCount),
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (leader != null) {
                // PP и место лидера не показываем: в этом ответе они мировые, а не в событии.
                Text(
                    text = stringResource(R.string.events_leader, leader.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    maxLines = maxLines(regular = 1),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Заглушка [EventRow] с лидером той же высоты. */
@Composable
internal fun EventRowSkeleton(shimmer: Shimmer, modifier: Modifier = Modifier) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        RowLayout(image = { ShimmerBox(Modifier.size(CoverSize), shimmer) }) {
            LineSkeleton(shimmer, MaterialTheme.typography.titleMedium, TitleWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.bodySmall, ValueWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.labelMedium, ValueWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.bodySmall, ValueWidthFraction)
        }
    }
}

/** Участник: место и PP в событии, а не в мире. Неизвестное место — прочерк. */
@Composable
internal fun ParticipantRow(participant: EventParticipant, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    // На крупном шрифте место стоит над ником: в своём столбце оно не оставило бы ему места.
    val placeStacked = LocalDensity.current.fontScale >= StackedFontScale
    BlStatsCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        RowLayout(
            leading = if (placeStacked) null else ({ Place(participant.rank) }),
            image = {
                PlayerAvatar(
                    avatarUrl = participant.avatarUrl,
                    name = participant.name,
                    size = AvatarSize,
                    decorative = true,
                )
            },
        ) {
            if (placeStacked) Place(participant.rank)
            val flag = countryFlagEmoji(participant.country)
            Text(
                text = if (flag.isEmpty()) participant.name else "$flag ${participant.name}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = maxLines(regular = 1),
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(DsR.string.ds_pp_value, formatDecimal(participant.pp, locale)),
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Место в событии; столбец одной ширины у мест до «#99», чтобы ники стояли друг под другом. */
@Composable
private fun Place(rank: Int) {
    val number = if (rank > 0) formatCount(rank, currentLocale()) else stringResource(R.string.event_place_unknown)
    Text(
        text = stringResource(R.string.maps_place, number),
        modifier = Modifier.widthIn(min = PlaceMinWidth),
        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
        softWrap = false,
    )
}

/** Заглушка [ParticipantRow]: той же высоты, аватар и строки на тех же местах. */
@Composable
internal fun ParticipantRowSkeleton(shimmer: Shimmer, modifier: Modifier = Modifier) {
    val placeStacked = LocalDensity.current.fontScale >= StackedFontScale
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        RowLayout(
            leading = if (placeStacked) null else ({ PlaceSkeleton(shimmer) }),
            image = { ShimmerBox(Modifier.size(AvatarSize).clip(CircleShape), shimmer) },
        ) {
            if (placeStacked) PlaceSkeleton(shimmer)
            LineSkeleton(shimmer, MaterialTheme.typography.titleMedium, TitleWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.labelMedium, ValueWidthFraction)
        }
    }
}

@Composable
private fun PlaceSkeleton(shimmer: Shimmer) {
    SizedPlaceholder(shimmer = shimmer, inset = 2.dp) { Place(rank = 1) }
}

@Composable
private fun RowLayout(
    image: @Composable () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    lines: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        image()
        Column(
            modifier = Modifier.weight(1f).testTag(RowLinesTag),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { lines() }
        trailing?.invoke()
    }
}

/** «1 player» / «245 players». Единица — отдельной строкой: форму plurals Android выбирает по языку системы. */
@Composable
private fun playersText(count: Int): String = if (count == 1) {
    stringResource(R.string.events_one_player)
} else {
    pluralStringResource(R.plurals.events_players, count, formatCount(count, currentLocale()))
}
