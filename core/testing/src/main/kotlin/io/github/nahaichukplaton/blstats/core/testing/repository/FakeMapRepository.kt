package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.repository.MapRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PreviewRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData

/** [MapRepository] в памяти. */
class FakeMapRepository(
    maps: List<MapInfo> = SampleData.maps,
) : MapRepository {
    /** Если задана, [getMap] завершается этой ошибкой. */
    var error: DataError? = null

    private val byHash = maps.associateBy { it.hash.lowercase() }

    override suspend fun getMap(hash: String): DataResult<MapInfo> {
        val failure = error
        val map = byHash[hash.lowercase()]
        return when {
            failure != null -> DataResult.Failure(failure)
            map == null -> DataResult.Failure(DataError.NotFound)
            else -> DataResult.Success(map)
        }
    }
}

/** [PreviewRepository] в памяти. */
class FakePreviewRepository(
    windows: Map<String, PreviewWindow> = SampleData.previewWindows,
) : PreviewRepository {
    /** Если задана, [getPreviewWindow] завершается этой ошибкой. */
    var error: DataError? = null

    private val byHash = windows.mapKeys { it.key.lowercase() }

    override suspend fun getPreviewWindow(hash: String): DataResult<PreviewWindow> {
        val failure = error
        val window = byHash[hash.lowercase()]
        return when {
            failure != null -> DataResult.Failure(failure)
            window == null -> DataResult.Failure(DataError.NotFound)
            else -> DataResult.Success(window)
        }
    }
}
