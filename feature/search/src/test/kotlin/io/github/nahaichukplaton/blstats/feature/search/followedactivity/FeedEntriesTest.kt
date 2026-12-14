package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FeedEntriesTest {
    private val base = PreviewFollowedActivity.feed.first().score
    private val a = FollowedPlayer("a", "Alice", null, mutual = true)
    private val b = FollowedPlayer("b", "Bob", null, mutual = false)

    private fun item(id: Long, player: FollowedPlayer) =
        FollowedScore(base.copy(id = id, playerId = player.id), player)

    private fun List<FeedEntry>.keys() = map { it.key }

    @Test
    fun `adjacent scores of one player share a single header`() {
        val entries = feedEntries(listOf(item(1, a), item(2, a), item(3, a)))

        assertEquals(listOf("author:a:3", "score:1", "score:2", "score:3"), entries.keys())
    }

    @Test
    fun `non adjacent scores of the same player make separate groups and the order is kept`() {
        val entries = feedEntries(listOf(item(1, a), item(2, b), item(3, a)))

        assertEquals(
            listOf("author:a:1", "score:1", "author:b:2", "score:2", "author:a:3", "score:3"),
            entries.keys(),
        )
    }

    @Test
    fun `only cards after the first in a group show their own time`() {
        val cards = feedEntries(listOf(item(1, a), item(2, a), item(3, b))).filterIsInstance<FeedEntry.Card>()

        assertEquals(listOf(false, true, false), cards.map { it.showTime })
    }

    @Test
    fun `the header carries the time of the newest score of the group`() {
        val newest = item(1, a)
        val older = FollowedScore(newest.score.copy(id = 2, postedAt = newest.score.postedAt.minusSeconds(60)), a)

        val header = feedEntries(listOf(newest, older)).first() as FeedEntry.Header

        assertEquals(newest.score.postedAt, header.postedAt)
    }

    @Test
    fun `a new score of another player on top does not change the other keys`() {
        val before = feedEntries(listOf(item(2, a), item(1, a)))

        val after = feedEntries(listOf(item(3, b), item(2, a), item(1, a)))

        assertEquals(before.keys(), after.keys().drop(2))
    }

    @Test
    fun `a new score of the same author on top keeps the header key and the header stays cached`() {
        val before = feedEntries(listOf(item(2, a), item(1, a)))

        val after = feedEntries(listOf(item(3, a), item(2, a), item(1, a)))

        assertEquals(before.first().key, after.first().key)
        val cached = cachedEntryKeys(after, setOf("score:2", "score:1"))
        assertEquals(setOf(before.first().key, "score:2", "score:1"), cached)
    }

    @Test
    fun `an empty feed has no entries`() {
        assertEquals(emptyList<FeedEntry>(), feedEntries(emptyList()))
    }

    @Test
    fun `a cached group header counts as cached with its oldest card`() {
        val entries = feedEntries(listOf(item(3, b), item(2, a), item(1, a)))

        val cached = cachedEntryKeys(entries, setOf("score:2", "score:1"))

        assertEquals(setOf("author:a:1", "score:2", "score:1"), cached)
        assertEquals(null, cachedEntryKeys(entries, null))
    }
}
