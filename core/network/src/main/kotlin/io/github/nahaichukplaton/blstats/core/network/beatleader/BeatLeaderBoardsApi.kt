package io.github.nahaichukplaton.blstats.core.network.beatleader

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Лидерборды карт и кланы BeatLeader. Пути и параметры проверены, см. docs/api-notes.md. */
internal interface BeatLeaderBoardsApi {
    /**
     * Лидерборд карты по его ID. Обёртки `metadata` нет: размер списка — в `plays`.
     * [countries] — коды стран через запятую в нижнем регистре. Параметр `friends=true` отвечает 404, не используем.
     */
    @GET("leaderboard/{id}")
    suspend fun getLeaderboard(
        @Path("id") leaderboardId: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
        @Query("countries") countries: String? = null,
    ): LeaderboardDto

    @GET("clans")
    suspend fun getClans(
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): PagedDto<ClanSummaryDto>

    /** Клан в `container`, участники — в `data`. */
    @GET("clan/{tag}")
    suspend fun getClan(
        @Path("tag") tag: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): ClanPageDto<PlayerDto>

    @GET("clan/{tag}/maps")
    suspend fun getClanMaps(
        @Path("tag") tag: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): ClanPageDto<ClanMapDto>
}
