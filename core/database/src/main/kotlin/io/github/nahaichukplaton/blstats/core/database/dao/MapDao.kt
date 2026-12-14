package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.nahaichukplaton.blstats.core.database.entity.MapEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PreviewWindowEntity

@Dao
abstract class MapDao {
    /** Карта по hash в нижнем регистре. */
    @Query("SELECT * FROM maps WHERE hash = :hash")
    abstract suspend fun getMap(hash: String): MapEntity?

    /**
     * Сохраняет карты, не затирая уже известные ссылки BeatSaver.
     *
     * Карты из скоров BeatLeader приходят без `previewUrl` и `downloadUrl`; если они уже были получены
     * из BeatSaver, остаются прежними.
     */
    @Transaction
    open suspend fun upsertMaps(maps: List<MapEntity>) {
        val known = maps.map { it.hash }.chunked(HASH_CHUNK).flatMap { getMaps(it) }.associateBy { it.hash }
        val merged = maps.map { map ->
            val existing = known[map.hash]
            map.copy(
                previewUrl = map.previewUrl ?: existing?.previewUrl,
                downloadUrl = map.downloadUrl ?: existing?.downloadUrl,
            )
        }
        upsert(merged)
    }

    @Query("SELECT * FROM maps WHERE hash IN (:hashes)")
    protected abstract suspend fun getMaps(hashes: List<String>): List<MapEntity>

    @Upsert
    protected abstract suspend fun upsert(maps: List<MapEntity>)

    /** Окно превью по hash в нижнем регистре. */
    @Query("SELECT * FROM preview_windows WHERE hash = :hash")
    abstract suspend fun getPreviewWindow(hash: String): PreviewWindowEntity?

    @Upsert
    abstract suspend fun upsertPreviewWindow(window: PreviewWindowEntity)

    private companion object {
        /** SQLite ограничивает число параметров запроса (999). */
        const val HASH_CHUNK = 500
    }
}
