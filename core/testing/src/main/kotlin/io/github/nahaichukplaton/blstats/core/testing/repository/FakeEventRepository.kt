package io.github.nahaichukplaton.blstats.core.testing.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.EventRepository
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * [EventRepository] в памяти: каждый список отдаётся одной страницей.
 *
 * @param participants участники по ID события; у события, которого тут нет, их нет, как и у сервера.
 */
class FakeEventRepository(
    private val events: List<BeatLeaderEvent> = SampleData.events,
    private val participants: Map<Int, List<EventParticipant>> =
        SampleData.events.associate { it.id to SampleData.eventParticipants },
) : EventRepository {
    /** Пока задана, списки, открытые заново, завершаются ошибкой загрузки. */
    var error: DataError? = null

    /** ID событий при каждом вызове [observeParticipants]. */
    val participantRequests = mutableListOf<Int>()

    override fun observeEvents(): Flow<PagingData<BeatLeaderEvent>> = flow { emit(pageOf(events, error)) }

    override fun observeParticipants(eventId: Int): Flow<PagingData<EventParticipant>> {
        participantRequests += eventId
        return flow { emit(pageOf(participants[eventId].orEmpty(), error)) }
    }
}
