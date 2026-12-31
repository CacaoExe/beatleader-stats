package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.http.apiCall

/** События BeatLeader. Исключений не бросает. `page` с 1, `count` — 1–100. Непонятные записи пропускаются. */
interface EventDataSource {
    /** Все события, новые первыми. */
    suspend fun getEvents(page: Int, count: Int): DataResult<Page<BeatLeaderEvent>>

    /** Участники события по возрастанию места. Для неизвестного события список пуст. */
    suspend fun getParticipants(eventId: Int, page: Int, count: Int): DataResult<Page<EventParticipant>>
}

internal class RetrofitEventDataSource(private val api: BeatLeaderMapsApi) : EventDataSource {
    override suspend fun getEvents(page: Int, count: Int): DataResult<Page<BeatLeaderEvent>> =
        apiCall { api.getEvents(page, count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toModelOrNull() }) }

    override suspend fun getParticipants(eventId: Int, page: Int, count: Int): DataResult<Page<EventParticipant>> =
        apiCall { api.getEventPlayers(eventId, page, count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toParticipantOrNull() }) }
}
