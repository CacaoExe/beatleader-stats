package io.github.nahaichukplaton.blstats.core.network.beatleader

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap

/** Карты, избранные плейлисты и события BeatLeader. Пути и параметры проверены, см. docs/api-notes.md. */
internal interface BeatLeaderMapsApi {
    /** Список карт. Фильтров у сервера десятки, поэтому нужные передаются в [filters]. */
    @GET("maps")
    suspend fun getMaps(
        @Query("page") page: Int,
        @Query("count") count: Int,
        @QueryMap filters: Map<String, String>,
    ): MapPageDto<BeatMapDto>

    /** Всегда 20 карт. `metadata` тут от другого списка, верить ей нельзя. */
    @GET("maps/trending/beatsaver")
    suspend fun getBeatSaverTrending(): MapPageDto<BeatMapDto>

    @GET("playlists/featured/paged")
    suspend fun getFeaturedPlaylists(
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): MapPageDto<FeaturedPlaylistDto>

    @GET("events")
    suspend fun getEvents(@Query("page") page: Int, @Query("count") count: Int): MapPageDto<EventDto>

    /** Для неизвестного события — 200 и пустой список. */
    @GET("event/{id}/players")
    suspend fun getEventPlayers(
        @Path("id") eventId: Int,
        @Query("page") page: Int,
        @Query("count") count: Int,
    ): MapPageDto<EventPlayerDto>
}
