package io.github.nahaichukplaton.blstats.core.database

import io.github.nahaichukplaton.blstats.core.database.mapper.toClanEntities
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FollowedActivityStoreTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var store: FollowedActivityStore

    private val owner = "owner"
    private val alice = FollowedPlayer("alice", "Alice", "https://example.com/a.png", mutual = true)
    private val bob = FollowedPlayer("bob", "Bob", null, mutual = false)

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        store = FollowedActivityStore(database)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `feed is sorted by date, newest first, with the author`() = runTest {
        store.replaceFollowing(owner, listOf(alice, bob))
        store.replaceFeedOf(
            owner,
            "alice",
            listOf(testScore(1, "alice", postedAtDay = 1), testScore(2, "alice", postedAtDay = 5)),
        )
        store.replaceFeedOf(owner, "bob", listOf(testScore(3, "bob", postedAtDay = 3)))

        val feed = store.observeScores(owner).first()

        assertEquals(listOf(2L, 3L, 1L), feed.map { it.score.id })
        assertEquals(listOf("Alice", "Bob", "Alice"), feed.map { it.authorName })
        assertEquals("https://example.com/a.png", feed.first().authorAvatarUrl)
        assertEquals(listOf(true, false, true), feed.map { it.authorMutual })
        assertEquals(testMap().hash, feed.first().map.hash)
    }

    @Test
    fun `the following list is limited to keep the NOT IN list small`() = runTest {
        fun many(count: Int) = (1..count).map { FollowedPlayer("p$it", "P$it", null, mutual = false) }

        store.replaceFollowing(owner, many(FollowedActivityStore.MAX_FOLLOWING))

        val error = runCatching { store.replaceFollowing(owner, many(FollowedActivityStore.MAX_FOLLOWING + 1)) }
            .exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `feed is limited to 50 scores`() = runTest {
        store.replaceFollowing(owner, listOf(alice))
        store.replaceFeedOf(owner, "alice", (1L..60L).map { testScore(it, "alice", postedAtDay = it) })

        val feed = store.observeScores(owner).first()

        assertEquals(50, feed.size)
        assertEquals(60L, feed.first().score.id)
        assertEquals(11L, feed.last().score.id)
    }

    @Test
    fun `feed of another owner is separate`() = runTest {
        store.replaceFollowing(owner, listOf(alice))
        store.replaceFollowing("other", listOf(alice))
        store.replaceFeedOf(owner, "alice", listOf(testScore(1, "alice")))

        assertTrue(store.observeScores("other").first().isEmpty())
    }

    @Test
    fun `replacing the feed of a player drops his old entries only`() = runTest {
        store.replaceFollowing(owner, listOf(alice, bob))
        store.replaceFeedOf(owner, "alice", listOf(testScore(1, "alice"), testScore(2, "alice")))
        store.replaceFeedOf(owner, "bob", listOf(testScore(3, "bob")))

        store.replaceFeedOf(owner, "alice", listOf(testScore(4, "alice"), testScore(2, "alice")))

        assertEquals(setOf(2L, 3L, 4L), store.observeScores(owner).first().map { it.score.id }.toSet())
    }

    @Test
    fun `replacing the following removes players and their scores that are gone`() = runTest {
        store.replaceFollowing(owner, listOf(alice, bob))
        store.replaceFeedOf(owner, "alice", listOf(testScore(1, "alice")))
        store.replaceFeedOf(owner, "bob", listOf(testScore(2, "bob")))
        savePlayer("alice", pp = 100.0)
        savePlayer("bob", pp = 200.0)

        store.replaceFollowing(owner, listOf(alice))

        assertEquals(listOf(1L), store.observeScores(owner).first().map { it.score.id })
        assertEquals(listOf("alice"), store.observeRanking(owner).first().map { it.player.id })
    }

    @Test
    fun `replacing with an empty following clears everything of the owner`() = runTest {
        store.replaceFollowing(owner, listOf(alice))
        store.replaceFeedOf(owner, "alice", listOf(testScore(1, "alice")))

        store.replaceFollowing(owner, emptyList())

        assertTrue(store.observeScores(owner).first().isEmpty())
    }

    @Test
    fun `ranking has followed players and the owner sorted by pp`() = runTest {
        store.replaceFollowing(owner, listOf(alice, bob))
        savePlayer("alice", pp = 100.0)
        savePlayer("bob", pp = 300.0)
        savePlayer(owner, pp = 200.0)
        savePlayer("stranger", pp = 999.0)

        val ranking = store.observeRanking(owner).first()

        assertEquals(listOf("bob", owner, "alice"), ranking.map { it.player.id })
    }

    @Test
    fun `ranking skips followed players that are not loaded yet`() = runTest {
        store.replaceFollowing(owner, listOf(alice, bob))
        savePlayer("bob", pp = 300.0)

        assertEquals(listOf("bob"), store.observeRanking(owner).first().map { it.player.id })
    }

    private suspend fun savePlayer(id: String, pp: Double) {
        val player = testPlayer(id).copy(pp = pp)
        database.playerDao().upsertPlayer(player.toEntity(), player.toClanEntities())
    }
}
