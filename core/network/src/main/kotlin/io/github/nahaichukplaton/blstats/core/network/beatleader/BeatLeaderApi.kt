package io.github.nahaichukplaton.blstats.core.network.beatleader

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Эндпоинты BeatLeader. Пути и параметры проверены, см. docs/api-notes.md. */
internal interface BeatLeaderApi {
    @GET("players")
    suspend fun searchPlayers(
        @Query("search") search: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): PagedDto<PlayerDto>

    /** Тот же `/players`, но без `search`: весь рейтинг в заданном порядке. */
    @GET("players")
    suspend fun getPlayers(
        @Query("sortBy") sortBy: String,
        @Query("order") order: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
        @Query("countries") countries: String? = null,
    ): PagedDto<PlayerDto>

    @GET("player/{id}")
    suspend fun getPlayer(@Path("id") id: String): PlayerDto

    /** Страница в обёртке `{metadata, data}`. [type] — `Following` (подписки) или `Followers` (подписчики). */
    @GET("player/{id}/followers")
    suspend fun getFollowers(
        @Path("id") playerId: String,
        @Query("type") type: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): PagedDto<FollowerDto>

    @GET("player/{id}/scores")
    @Suppress("LongParameterList")
    suspend fun getPlayerScores(
        @Path("id") playerId: String,
        @Query("sortBy") sortBy: String,
        @Query("order") order: String,
        @Query("page") page: Int,
        @Query("count") count: Int,
        @Query("search") search: String? = null,
    ): PagedDto<ScoreDto>

    /** Массив без обёртки, от новых точек к старым. [count] — число дней. */
    @GET("player/{id}/history")
    suspend fun getHistory(
        @Path("id") playerId: String,
        @Query("count") count: Int,
    ): List<HistoryPointDto>

    /** Массив без обёртки; пустой массив — у игрока нет достижений. */
    @GET("player/{id}/achievements")
    suspend fun getAchievements(@Path("id") playerId: String): List<AchievementDto>

    /** Скор с данными карты в полях `song` и `difficulty`. */
    @GET("score/{id}")
    suspend fun getScore(@Path("id") scoreId: Long): ScoreDto

    /** Есть только в полной (недокументированной) спецификации. 404 — игрок карту не играл. */
    @GET("score/{playerId}/{hash}/{diff}/{mode}")
    suspend fun getScoreOnMap(
        @Path("playerId") playerId: String,
        @Path("hash") hash: String,
        @Path("diff") difficulty: String,
        @Path("mode") mode: String,
    ): ScoreDto
}
