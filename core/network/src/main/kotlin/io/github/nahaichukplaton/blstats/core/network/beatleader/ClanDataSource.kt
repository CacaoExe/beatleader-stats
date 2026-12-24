package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.http.apiCall

/** Кланы BeatLeader. Возвращает доменные модели, исключений не бросает. [page] с 1, [count] — 1–100. */
interface ClanDataSource {
    /** Рейтинг кланов. [search] ищет по тегу и названию; `null` или пустая строка — весь список. */
    suspend fun getClans(
        sort: ClanSort,
        page: Int,
        count: Int,
        search: String? = null,
    ): DataResult<Page<ClanSummary>>

    /** Клан по тегу. `NotFound`, если такого клана нет. */
    suspend fun getClan(tag: String): DataResult<ClanDetails>

    /**
     * Участники клана. В [Player] заполнены только поля списка: ник, аватар, страна, PP и ранги;
     * `stats` и `clans` пусты.
     */
    suspend fun getClanMembers(
        tag: String,
        sort: ClanMemberSort,
        page: Int,
        count: Int,
    ): DataResult<Page<Player>>

    /** Карты, где у клана есть скоры. Элементы без распознанной карты или сложности пропускаются. */
    suspend fun getClanMaps(tag: String, sort: ClanMapSort, page: Int, count: Int): DataResult<Page<ClanMap>>

    /**
     * До [count] последних точек истории, от старых к новым. Нужен числовой [ClanSummary.id], а не тег.
     * Для неизвестного клана список пуст.
     */
    suspend fun getClanHistory(clanId: Int, count: Int): DataResult<List<ClanHistoryPoint>>

    /** Карта захватов: около 4 тысяч точек, поэтому вызывать не с главного потока. */
    suspend fun getGlobalMap(): DataResult<GlobalMap>
}

internal class RetrofitClanDataSource(private val api: BeatLeaderBoardsApi) : ClanDataSource {
    override suspend fun getClans(
        sort: ClanSort,
        page: Int,
        count: Int,
        search: String?,
    ): DataResult<Page<ClanSummary>> = apiCall {
        api.getClans(
            page = page,
            count = count.coercePageSize(),
            sortBy = sort.sortBy,
            order = DESC,
            search = search?.trim()?.takeIf(String::isNotEmpty),
        )
    }.map { dto -> dto.metadata.toPage(dto.data.map { it.toModel() }) }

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

    override suspend fun getClanMembers(
        tag: String,
        sort: ClanMemberSort,
        page: Int,
        count: Int,
    ): DataResult<Page<Player>> = apiCall { api.getClan(tag, page, count.coercePageSize(), sort.sortBy, DESC) }
        .map { dto -> dto.metadata.toPage(dto.data.map { it.toModel() }) }

    override suspend fun getClanMaps(
        tag: String,
        sort: ClanMapSort,
        page: Int,
        count: Int,
    ): DataResult<Page<ClanMap>> = apiCall {
        api.getClanMaps(tag, page, count.coercePageSize(), sort.sortBy, sort.order)
    }.map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toModelOrNull(sort) }) }

    override suspend fun getClanHistory(clanId: Int, count: Int): DataResult<List<ClanHistoryPoint>> =
        apiCall { api.getClanHistory(clanId, count) }.map { it.toClanHistory() }

    override suspend fun getGlobalMap(): DataResult<GlobalMap> = apiCall { api.getGlobalMap() }.map { it.toModel() }

    private val ClanSort.sortBy: String
        get() = when (this) {
            ClanSort.Captured -> "captures"
            ClanSort.Pp -> "pp"
            ClanSort.Accuracy -> "acc"
            ClanSort.Players -> "count"
            // У `/clans` это средний ранг игроков, а не место клана.
            ClanSort.AverageRank -> "rank"
        }

    private val ClanMemberSort.sortBy: String
        get() = when (this) {
            ClanMemberSort.Pp -> "pp"
            ClanMemberSort.Accuracy -> "acc"
        }

    private val ClanMapSort.sortBy: String
        get() = when (this) {
            ClanMapSort.CapturedFirst -> "rank"
            ClanMapSort.EasiestToLose -> "tohold"
            ClanMapSort.EasiestToCapture -> "toconquer"
        }

    /** `tohold` и `toconquer` проверены без `order`: сервер сам отдаёт их от меньшей разницы. */
    private val ClanMapSort.order: String?
        get() = when (this) {
            ClanMapSort.CapturedFirst -> ASC
            ClanMapSort.EasiestToLose, ClanMapSort.EasiestToCapture -> null
        }

    private companion object {
        const val ASC = "asc"
        const val DESC = "desc"
    }
}
