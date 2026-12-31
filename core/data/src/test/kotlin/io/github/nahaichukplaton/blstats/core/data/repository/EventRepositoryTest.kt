package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.testing.asSnapshot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class EventRepositoryTest {
    private val network = FakeEventDataSource()
    private val repository: EventRepository = NetworkEventRepository(network)

    @Test
    fun `events are paged`() = runTest {
        network.events = (1..76).map(::testEvent)

        assertEquals(network.events, repository.observeEvents().asSnapshot { scrollTo(index = 75) })
    }

    @Test
    fun `participants are paged for the event`() = runTest {
        network.participants[88] = (1..65).map(::testParticipant)
        network.participants[87] = listOf(testParticipant(1))

        val participants = repository.observeParticipants(88).asSnapshot { scrollTo(index = 64) }

        assertEquals(network.participants[88], participants)
    }
}
