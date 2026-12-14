package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MapLeaderboardRepositoryTest {
    private lateinit var network: FakeMapLeaderboardDataSource
    private lateinit var repository: MapLeaderboardRepository

    @Before
    fun setUp() {
        network = FakeMapLeaderboardDataSource()
        repository = NetworkMapLeaderboardRepository(network)
        network.boards["lb"] = (1L..100L).map { testEntry(it, country = if (it % 2 == 0L) "FR" else "US") }
    }

    @Test
    fun `leaderboard info takes the smallest page`() = runTest {
        val result = repository.getLeaderboard("lb")

        assertEquals(100, (result as DataResult.Success).data.totalPlays)
        assertEquals(listOf(PageRequest("lb", page = 1, count = 1, country = null)), network.requests)
    }

    @Test
    fun `leaderboard info with a country counts only that country`() = runTest {
        val result = repository.getLeaderboard("lb", country = "FR")

        assertEquals(50, (result as DataResult.Success).data.totalPlays)
        assertEquals("FR", network.requests.single().country)
    }

    @Test
    fun `unknown leaderboard is NotFound`() = runTest {
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getLeaderboard("nope"))
    }

    @Test
    fun `entries are paged until the plays total`() = runTest {
        val entries = repository.observeEntries("lb").asSnapshot { scrollTo(index = 99) }

        assertEquals((1L..100L).toList(), entries.map { it.scoreId })
        assertTrue(network.requests.map { it.page }.containsAll(listOf(1, 2)))
        assertTrue(network.requests.all { it.country == null && it.key == "lb" })
    }

    @Test
    fun `entries are filtered by country`() = runTest {
        val entries = repository.observeEntries("lb", country = "FR").asSnapshot { scrollTo(index = 49) }

        assertEquals(50, entries.size)
        assertTrue(entries.all { it.player.country == "FR" })
        assertTrue(network.requests.all { it.country == "FR" })
    }
}
