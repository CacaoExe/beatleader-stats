package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.CapturedMap
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.http.apiCall

/** Кланы BeatLeader. Возвращает доменные модели, исключений не бросает. [page] с 1, [count] — 1–100. */
interface ClanDataSource {
    /** Рейтинг кланов (по PP, как отдаёт сервер). */
    suspend fun getClans(page: Int, count: Int): DataResult<Page<ClanSummary>>

    /** Клан по тегу. `NotFound`, если такого клана нет. */
    suspend fun getClan(tag: String): DataResult<ClanDetails>

    /**
     * Участники клана. В [Player] заполнены только поля списка: ник, аватар, страна, PP и ранги;
     * `stats` и `clans` пусты.
     */
    suspend fun getClanMembers(tag: String, page: Int, count: Int): DataResult<Page<Player>>

    /** Карты, захваченные кланом. Элементы без распознанной карты или сложности пропускаются. */
    suspend fun getClanMaps(tag: String, page: Int, count: Int): DataResult<Page<CapturedMap>>
}

internal class RetrofitClanDataSource(private val api: BeatLeaderBoardsApi) : ClanDataSource {
    override suspend fun getClans(page: Int, count: Int): DataResult<Page<ClanSummary>> =
        apiCall { api.getClans(page, count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.map { it.toModel() }) }

    // Сам клан лежит в container, а участников этот запрос тоже возвращает: просим одного, чтобы не тянуть лишнее.
    override suspend fun getClan(tag: String): DataResult<ClanDetails> =
        when (val result = apiCall { api.getClan(tag, page = 1, count = 1) }) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                val container = result.data.container
                if (container == null) {
                    DataResult.Failure(DataError.Unknown("Clan $tag has no container"))
                } else {
                    DataResult.Success(
                        ClanDetails(summary = container.toModel(), description = container.description.orEmpty()),
                    )
                }
            }
        }

    override suspend fun getClanMembers(tag: String, page: Int, count: Int): DataResult<Page<Player>> =
        apiCall { api.getClan(tag, page, count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.map { it.toModel() }) }

    override suspend fun getClanMaps(tag: String, page: Int, count: Int): DataResult<Page<CapturedMap>> =
        apiCall { api.getClanMaps(tag, page, count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toModelOrNull() }) }
}
