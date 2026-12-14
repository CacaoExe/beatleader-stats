package io.github.nahaichukplaton.blstats.core.model

import kotlin.time.Duration

/**
 * Карта (песня).
 *
 * @property previewUrl mp3-превью с CDN BeatSaver; `null`, пока карта не запрошена у BeatSaver.
 * @property downloadUrl zip карты с CDN BeatSaver; `null`, пока карта не запрошена у BeatSaver.
 */
data class MapInfo(
    val hash: String,
    val name: String,
    val subName: String,
    val author: String,
    val mapper: String,
    val coverUrl: String?,
    val bpm: Double,
    val duration: Duration,
    val previewUrl: String? = null,
    val downloadUrl: String? = null,
)

/** Фрагмент песни, который игра проигрывает в меню выбора уровня (из `Info.dat`). */
data class PreviewWindow(
    val start: Duration,
    val duration: Duration,
) {
    val end: Duration get() = start + duration
}
