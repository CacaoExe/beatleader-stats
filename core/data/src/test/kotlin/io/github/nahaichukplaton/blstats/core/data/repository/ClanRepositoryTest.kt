package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ClanRepositoryTest {
    private lateinit var network: FakeClanDataSource
    private lateinit var repository: ClanRepository

    @Before
    fun setUp() {
        network = FakeClanDataSource()
        repository = NetworkClanRepository(network)
    }

    @Test
    fun `clan ranking is paged from the network`() = runTest {
        network.clans = (1..70).map(::testClan)

        val clans = repository.observeClans().asSnapshot { scrollTo(index = 69) }

        assertEquals((1..70).toList(), clans.map { it.id })
        assertEquals(listOf(1, 2, 3), network.requests.map { it.page }.distinct())
        assertEquals(setOf("clans"), network.requests.map { it.key }.toSet())
    }

    @Test
    fun `clan details come from the data source`() = runTest {
        val details = ClanDetails(testClan(1), description = "Cats")
        network.details["C1"] = details

        assertEquals(DataResult.Success(details), repository.getClan("C1"))
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getClan("nope"))
    }

    @Test
    fun `members are paged under the clan tag`() = runTest {
        network.members["C1"] = (1..40).map { testPlayer("m$it", rank = it) }

        val members = repository.observeMembers("C1").asSnapshot { scrollTo(index = 39) }

        assertEquals(40, members.size)
        assertEquals("m1", members.first().id)
        assertEquals(setOf("members:C1"), network.requests.map { it.key }.toSet())
    }

    @Test
    fun `captured maps are paged under the clan tag`() = runTest {
        network.maps["C1"] = (1..35).map(::testCapturedMap)

        val maps = repository.observeCapturedMaps("C1").asSnapshot { scrollTo(index = 34) }

        assertEquals((1..35).map { "lb$it" }, maps.map { it.leaderboardId })
        assertEquals(setOf("maps:C1"), network.requests.map { it.key }.toSet())
    }
}
