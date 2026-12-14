package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.dao.MapDao
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.network.beatsaver.MapArchiveDataSource
import javax.inject.Inject

/**
 * [PreviewRepository] поверх Room и архива карты с BeatSaver.
 *
 * `Info.dat` у версии карты не меняется, поэтому сохранённое окно отдаётся из базы без запросов.
 * Ошибки не кэшируются: следующий вызов снова идёт в сеть. Сбой записи в базу окно из архива не прячет.
 */
internal class OfflineFirstPreviewRepository @Inject constructor(
    private val mapRepository: MapRepository,
    private val archive: MapArchiveDataSource,
    private val mapDao: MapDao,
    private val log: DataLog,
) : PreviewRepository {
    override suspend fun getPreviewWindow(hash: String): DataResult<PreviewWindow> =
        log.guardStorage("read the preview window") {
            val key = hash.lowercase()
            val cached = mapDao.getPreviewWindow(key)
            if (cached != null) DataResult.Success(cached.toModel()) else loadPreviewWindow(key)
        }

    private suspend fun loadPreviewWindow(hash: String): DataResult<PreviewWindow> =
        when (val map = mapRepository.getMap(hash)) {
            is DataResult.Failure -> map
            is DataResult.Success -> {
                // Версия карты без ссылки на архив: взять `Info.dat` неоткуда.
                val window = map.data.downloadUrl?.let { archive.getPreviewWindow(it) }
                    ?: DataResult.Failure(DataError.NotFound)
                if (window is DataResult.Success) {
                    log.bestEffort("cache the preview window") {
                        mapDao.upsertPreviewWindow(window.data.toEntity(hash))
                    }
                }
                window
            }
        }
}
