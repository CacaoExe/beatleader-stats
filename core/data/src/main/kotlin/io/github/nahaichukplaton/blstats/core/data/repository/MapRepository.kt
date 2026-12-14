package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo

/** Карты из BeatSaver. */
interface MapRepository {
    /**
     * Карта по hash (регистр не важен) с заполненными `previewUrl` и `downloadUrl`.
     *
     * Если карты нет в BeatSaver, возвращает ошибку `NotFound`.
     */
    suspend fun getMap(hash: String): DataResult<MapInfo>
}
