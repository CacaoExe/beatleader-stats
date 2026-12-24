package io.github.nahaichukplaton.blstats.core.testing.repository

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FakePlayerRepositoryTest {
    private val repository = FakePlayerRepository()
    private val alice = SampleData.alice

    @Test
    fun `observePlayer emits null and then the player after refresh`() = runTest {
        repository.observePlayer(alice.id).test {
            assertNull(awaitItem())

            assertEquals(DataResult.Success(Unit), repository.refreshPlayer(alice.id))

            assertEquals(alice, awaitItem())
        }
    }

    @Test
    fun `refresh picks up a changed remote player`() = runTest {
        repository.refreshPlayer(alice.id)
        val updated = alice.copy(pp = alice.pp + 100, rank = alice.rank - 10)

        repository.setRemotePlayer(updated)
        repository.refreshPlayer(alice.id)

        assertEquals(updated, repository.observePlayer(alice.id).first())
    }

    @Test
    fun `refresh of unknown player fails with NotFound and leaves cache empty`() = runTest {
        assertEquals(DataResult.Failure(DataError.NotFound), repository.refreshPlayer("no-such-id"))
        assertNull(repository.observePlayer("no-such-id").first())
    }

    @Test
    fun `network error fails refresh and keeps cached player`() = runTest {
        repository.refreshPlayer(alice.id)
        repository.error = DataError.Network

        assertEquals(DataResult.Failure(DataError.Network), repository.refreshPlayer(alice.id))
        assertEquals(alice, repository.observePlayer(alice.id).first())
    }

    @Test
    fun `search matches name ignoring case`() = runTest {
        assertEquals(DataResult.Success(listOf(alice)), repository.search("ALI"))
    }

    @Test
    fun `search without matches succeeds with empty list`() = runTest {
        assertEquals(DataResult.Success(emptyList<Nothing>()), repository.search("zzz"))
    }

    @Test
    fun `blank search query gives empty list`() = runTest {
        assertEquals(DataResult.Success(emptyList<Nothing>()), repository.search("  "))
    }

    @Test
    fun `following returns the configured list and nothing for other players`() = runTest {
        val followed = FollowedPlayer(id = "1", name = "Bob", avatarUrl = null, mutual = false)
        repository.remoteFollowing[alice.id] = listOf(followed)

        assertEquals(DataResult.Success(listOf(followed)), repository.following(alice.id))
        assertEquals(DataResult.Success(emptyList<Nothing>()), repository.following("unknown"))
    }

    @Test
    fun `followers are served from remoteFollowers and the request is counted`() = runTest {
        val follower = FollowedPlayer(id = "2", name = "Carol", avatarUrl = null, mutual = true)
        repository.remoteFollowers[alice.id] = listOf(follower)

        assertEquals(DataResult.Success(listOf(follower)), repository.followers(alice.id))
        assertEquals(DataResult.Success(emptyList<Nothing>()), repository.followers("unknown"))
        assertEquals(listOf(alice.id, "unknown"), repository.followersRequests)
        assertEquals(emptyList<String>(), repository.followingRequests)
    }

    @Test
    fun `top players are the remote players ordered by rank`() = runTest {
        repository.setRemotePlayer(SampleData.bob.copy(rank = 1))

        assertEquals(
            DataResult.Success(PlayerRankingPage(listOf(SampleData.bob.copy(rank = 1), alice), total = 2)),
            repository.topPlayers(null),
        )
    }

    @Test
    fun `top players come in pages with the size of the whole ranking`() = runTest {
        val ranked = List(60) { alice.copy(id = "$it", rank = it + 1) }
        val large = FakePlayerRepository(remotePlayers = ranked)

        assertEquals(DataResult.Success(PlayerRankingPage(ranked.drop(50), total = 60)), large.topPlayers(null, 2))
        assertEquals(DataResult.Success(PlayerRankingPage(emptyList(), total = 60)), large.topPlayers(null, 3))
    }

    @Test
    fun `search fails with the configured error`() = runTest {
        repository.error = DataError.RateLimited()

        assertEquals(DataResult.Failure(DataError.RateLimited()), repository.search("ali"))
    }

    @Test
    fun `rank history is empty until refreshed and then ordered from old to new`() = runTest {
        repository.observeRankHistory(alice.id).test {
            assertEquals(emptyList<Nothing>(), awaitItem())

            repository.refreshRankHistory(alice.id)

            val history = awaitItem()
            assertEquals(SampleData.rankHistory(alice.id).size, history.size)
            assertEquals(history.sortedBy { it.timestamp }, history)
        }
    }

    @Test
    fun `rank history refresh keeps only the requested number of latest days`() = runTest {
        repository.refreshRankHistory(alice.id, days = 3)

        val history = repository.observeRankHistory(alice.id).first()
        assertEquals(SampleData.rankHistory(alice.id).sortedBy { it.timestamp }.takeLast(3), history)
    }
}
