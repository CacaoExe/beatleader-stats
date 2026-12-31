package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.network.beatleader.EventDataSource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * События BeatLeader и их участники. Карты события — [MapCatalogRepository.observePlaylistMaps]
 * с [BeatLeaderEvent.playlistId].
 *
 * Не кэшируется в Room, как и [MapCatalogRepository]. Ошибка страницы приходит в UI как `LoadState.Error`
 * с [DataErrorException] внутри.
 */
interface EventRepository {
    /** Все события страницами, новые первыми. */
    fun observeEvents(): Flow<PagingData<BeatLeaderEvent>>

    /** Участники события страницами по возрастанию места в нём. Для неизвестного события список пуст. */
    fun observeParticipants(eventId: Int): Flow<PagingData<EventParticipant>>
}

internal class NetworkEventRepository @Inject constructor(
    private val network: EventDataSource,
) : EventRepository {
    override fun observeEvents(): Flow<PagingData<BeatLeaderEvent>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getEvents(page, count) }

    override fun observeParticipants(eventId: Int): Flow<PagingData<EventParticipant>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getParticipants(eventId, page, count) }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
