package io.github.nahaichukplaton.blstats.core.network.beatleader

import retrofit2.http.GET
import retrofit2.http.Headers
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

    /** [search] ищет по тегу и названию и сочетается с сортировкой. */
    @GET("clans")
    suspend fun getClans(
        @Query("page") page: Int,
        @Query("count") count: Int,
        @Query("sortBy") sortBy: String,
        @Query("order") order: String,
        @Query("search") search: String? = null,
    ): PagedDto<ClanSummaryDto>

    /** Клан в `container`, участники — в `data`. Параметр `sort` сервер игнорирует, работает только [sortBy]. */
    @GET("clan/{tag}")
    suspend fun getClan(
        @Path("tag") tag: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
        @Query("sortBy") sortBy: String? = null,
        @Query("order") order: String? = null,
    ): ClanPageDto<PlayerDto>

    @GET("clan/{tag}/maps")
    suspend fun getClanMaps(
        @Path("tag") tag: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
        @Query("sortBy") sortBy: String,
        @Query("order") order: String?,
    ): ClanPageDto<ClanMapDto>

    /** [clanId] только числовой: на тег сервер отвечает 200 и одной нулевой точкой. Точки идут от новых к старым. */
    @GET("clan/{id}/history")
    suspend fun getClanHistory(
        @Path("id") clanId: Int,
        @Query("count") count: Int,
    ): List<ClanHistoryPointDto>

    /**
     * Редирект на файл около 1 МБ с подписанной ссылкой, которая каждый раз новая. В кэш файл не пишем: по новой ссылке
     * его там не найти, а место он занял бы.
     */
    @Headers("Cache-Control: no-store")
    @GET("clans/globalmap")
    suspend fun getGlobalMap(): GlobalMapDto
}
