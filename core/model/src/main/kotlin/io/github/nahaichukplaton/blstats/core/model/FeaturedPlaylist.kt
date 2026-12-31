package io.github.nahaichukplaton.blstats.core.model

/**
 * Избранный плейлист BeatLeader.
 *
 * @property id ID самого плейлиста, по нему запрашиваются карты.
 * @property description может быть пустым.
 * @property mapCount сколько карт заявлено в плейлисте. С числом карт, которые знает BeatLeader, может не совпадать.
 * @property ownerUrl ссылка на страницу автора, внешняя.
 */
data class FeaturedPlaylist(
    val id: Int,
    val title: String,
    val description: String,
    val coverUrl: String?,
    val mapCount: Int,
    val owner: String,
    val ownerAvatarUrl: String?,
    val ownerUrl: String?,
)
