package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder

// DTO карт, избранных плейлистов и событий. Обязательные поля тоже nullable: элемент без них пропускает маппер.

/** Как [PagedDto], но элемент, который не разбирается, пропускается, а не роняет всю страницу. */
@Serializable
internal data class MapPageDto<T>(
    val metadata: PageMetadataDto,
    @Serializable(with = LenientListSerializer::class)
    val data: List<T> = emptyList(),
)

@Serializable
internal data class BeatMapDto(
    val id: String? = null,
    val hash: String? = null,
    val name: String? = null,
    val subName: String? = null,
    val author: String? = null,
    val mapper: String? = null,
    val coverImage: String? = null,
    val bpm: Double = 0.0,
    // Секунды; у карт из игры дробные.
    val duration: Double = 0.0,
    val uploadTime: Long = 0,
    // Только в /maps/trending/beatsaver.
    val upvotes: Int? = null,
    @Serializable(with = LenientListSerializer::class)
    val difficulties: List<BeatMapDifficultyDto> = emptyList(),
)

/**
 * Сложность карты в `/maps`: поля [DifficultyDto] и сведения о лидерборде.
 *
 * @property plays сервер считает его только при `sortBy=playcount`, в остальных списках там 0.
 */
@Serializable
internal data class BeatMapDifficultyDto(
    val leaderboardId: String? = null,
    val attempts: Int = 0,
    val plays: Int = 0,
    val value: Int = 0,
    val difficultyName: String? = null,
    val modeName: String? = null,
    val status: Int = 0,
    val stars: Double? = null,
)

/** `id` в ответе — номер записи в списке избранного, а не плейлиста, поэтому не читаем: нужен ID из [playlistLink]. */
@Serializable
internal data class FeaturedPlaylistDto(
    val playlistLink: String? = null,
    val cover: String? = null,
    val title: String? = null,
    val description: String? = null,
    val mapCount: Int = 0,
    val owner: String? = null,
    val ownerCover: String? = null,
    val ownerLink: String? = null,
)

@Serializable
internal data class EventDto(
    val id: Int? = null,
    val name: String? = null,
    val endDate: Long = 0,
    // 0, если карт у события нет.
    val playlistId: Int = 0,
    val image: String? = null,
    val description: String? = null,
    val playerCount: Int = 0,
    val leader: EventPlayerDto? = null,
    val eventType: Int = 0,
)

/**
 * Игрок события. Как лидер в `/events` он приходит с мировыми [pp] и рангами, а как участник
 * в `/event/{id}/players` — с результатами в событии, и [pp] там не всегда PP (см. [EventScoreUnit]).
 */
@Serializable
internal data class EventPlayerDto(
    val id: String? = null,
    val name: String? = null,
    val avatar: String? = null,
    val country: String? = null,
    val pp: Double = 0.0,
    val rank: Int = 0,
    val countryRank: Int = 0,
)

/** Список, из которого выброшены элементы, не подошедшие под [element]. Не массив — пустой список. */
internal class LenientListSerializer<T>(private val element: KSerializer<T>) : KSerializer<List<T>> {
    private val delegate = ListSerializer(element)

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<T> {
        val input = decoder as JsonDecoder
        val items = input.decodeJsonElement() as? JsonArray ?: return emptyList()
        // SerializationException — частный случай IllegalArgumentException.
        return items.mapNotNull { item ->
            try {
                input.json.decodeFromJsonElement(element, item)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<T>) = delegate.serialize(encoder, value)
}
