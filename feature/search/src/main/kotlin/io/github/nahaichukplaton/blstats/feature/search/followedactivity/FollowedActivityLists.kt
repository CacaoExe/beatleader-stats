package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.ListItemEntrance
import io.github.nahaichukplaton.blstats.core.designsystem.component.ListItemEntranceTracker
import io.github.nahaichukplaton.blstats.core.model.Player
import java.time.Instant

private const val FeedType = "followed-score"
private const val FeedHeaderType = "followed-author"
private const val RankingType = "followed-player"

private val ListPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/** Лента: заголовок автора над группой его скоров; новые строки въезжают лесенкой, сдвинутые плавно съезжают. */
@Composable
internal fun FeedList(
    entries: List<FeedEntry>,
    now: Instant,
    tracker: ListItemEntranceTracker,
    onScoreClick: (scoreId: Long) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
    listState: LazyListState,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = entries,
            key = { _, entry -> entry.key },
            contentType = { _, entry -> if (entry is FeedEntry.Header) FeedHeaderType else FeedType },
        ) { index, entry ->
            ListItemEntrance(
                key = entry.key,
                index = index,
                tracker = tracker,
                modifier = Modifier.animateItem(),
            ) {
                when (entry) {
                    is FeedEntry.Header -> FeedHeader(entry, now, onPlayerClick)
                    is FeedEntry.Card -> FeedCard(entry, now, onScoreClick)
                }
            }
        }
    }
}

/** Рейтинг по PP; владелец выделен. */
@Composable
internal fun RankingList(
    items: List<Player>,
    ownerId: String,
    tracker: ListItemEntranceTracker,
    onPlayerClick: (playerId: String) -> Unit,
    listState: LazyListState,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> item.listKey() },
            contentType = { _, _ -> RankingType },
        ) { index, player ->
            ListItemEntrance(
                key = player.listKey(),
                index = index,
                tracker = tracker,
                modifier = Modifier.animateItem(),
            ) {
                RankingRow(
                    player = player,
                    place = index + 1,
                    isOwner = player.id == ownerId,
                    onClick = { onPlayerClick(player.id) },
                )
            }
        }
    }
}
