package io.github.nahaichukplaton.blstats.core.network.beatsaver

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.network.http.apiCall
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import kotlin.time.Duration.Companion.seconds

/** Сетевой доступ к BeatSaver. Возвращает доменные модели, исключений не бросает. */
interface BeatSaverDataSource {
    /**
     * Карта по hash (регистр не важен) с `previewUrl`, `coverUrl` и `downloadUrl` той версии, чей hash запрошен.
     *
     * `NotFound`, если карты нет или среди её версий нет версии с таким hash.
     */
    suspend fun getMap(hash: String): DataResult<MapInfo>
}

internal interface BeatSaverApi {
    @GET("maps/hash/{hash}")
    suspend fun getMapByHash(@Path("hash") hash: String): BeatSaverMapDto
}

@Serializable
internal data class BeatSaverMapDto(
    val metadata: BeatSaverMetadataDto,
    val versions: List<BeatSaverVersionDto> = emptyList(),
)

@Serializable
internal data class BeatSaverMetadataDto(
    val bpm: Double = 0.0,
    val duration: Int = 0,
    val songName: String,
    val songSubName: String? = null,
    val songAuthorName: String? = null,
    val levelAuthorName: String? = null,
)

@Serializable
internal data class BeatSaverVersionDto(
    val hash: String,
    @SerialName("downloadURL") val downloadUrl: String? = null,
    @SerialName("coverURL") val coverUrl: String? = null,
    @SerialName("previewURL") val previewUrl: String? = null,
)

/** `null`, если среди версий карты нет версии с [hash]. */
internal fun BeatSaverMapDto.toModelOrNull(hash: String): MapInfo? {
    val version = versions.firstOrNull { it.hash.equals(hash, ignoreCase = true) } ?: return null
    return MapInfo(
        hash = version.hash,
        name = metadata.songName,
        subName = metadata.songSubName.orEmpty(),
        author = metadata.songAuthorName.orEmpty(),
        mapper = metadata.levelAuthorName.orEmpty(),
        coverUrl = version.coverUrl,
        bpm = metadata.bpm,
        duration = metadata.duration.seconds,
        previewUrl = version.previewUrl,
        downloadUrl = version.downloadUrl,
    )
}

internal class RetrofitBeatSaverDataSource(private val api: BeatSaverApi) : BeatSaverDataSource {
    override suspend fun getMap(hash: String): DataResult<MapInfo> =
        when (val result = apiCall { api.getMapByHash(hash) }) {
            is DataResult.Failure -> result
            is DataResult.Success ->
                result.data.toModelOrNull(hash)
                    ?.let { DataResult.Success(it) }
                    ?: DataResult.Failure(DataError.NotFound)
        }
}
