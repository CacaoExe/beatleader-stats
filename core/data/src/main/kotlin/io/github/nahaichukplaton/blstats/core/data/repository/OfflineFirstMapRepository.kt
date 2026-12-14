package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.dao.MapDao
import io.github.nahaichukplaton.blstats.core.database.entity.MapEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.beatsaver.BeatSaverDataSource
import javax.inject.Inject

/**
 * [MapRepository] поверх Room и BeatSaver.
 *
 * Ссылки BeatSaver у версии карты не меняются, поэтому карта с известными ссылками отдаётся из базы
 * без запроса. Ошибки не кэшируются: следующий вызов снова идёт в сеть. Сбой записи в базу карту из сети
 * не прячет: она отдаётся, а ссылки подтянутся заново при следующем вызове.
 */
internal class OfflineFirstMapRepository @Inject constructor(
    private val network: BeatSaverDataSource,
    private val mapDao: MapDao,
    private val log: DataLog,
) : MapRepository {
    override suspend fun getMap(hash: String): DataResult<MapInfo> = log.guardStorage("read the map") {
        val key = hash.lowercase()
        val cached = mapDao.getMap(key)
        if (cached != null && cached.hasLinks) {
            DataResult.Success(cached.toModel())
        } else {
            network.getMap(key).map { fetched ->
                // Карта, уже известная из скоров BeatLeader, остаётся как была: добавляются только ссылки.
                val entity = cached?.copy(previewUrl = fetched.previewUrl, downloadUrl = fetched.downloadUrl)
                    ?: fetched.toEntity()
                log.bestEffort("cache the map") { mapDao.upsertMaps(listOf(entity)) }
                entity.toModel()
            }
        }
    }

    private val MapEntity.hasLinks: Boolean get() = previewUrl != null && downloadUrl != null
}
