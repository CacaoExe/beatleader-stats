package io.github.nahaichukplaton.blstats.core.network.beatsaver

import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val BYTE_ORDER_MARK = '\uFEFF'

/**
 * Окно превью из текста `Info.dat`; `null`, если текст не JSON-объект.
 *
 * v4 хранит окно в `audio.previewStartTime`/`audio.previewDuration`, v2 — в корне как
 * `_previewStartTime`/`_previewDuration`. Отсутствующее или некорректное значение считается нулём,
 * как это делает BeatSaver.
 */
internal fun parsePreviewWindow(infoDat: String): PreviewWindow? {
    val root = try {
        Json.parseToJsonElement(infoDat.trimStart(BYTE_ORDER_MARK))
    } catch (_: SerializationException) {
        null
    } as? JsonObject ?: return null

    val audio = root["audio"] as? JsonObject
    return if (audio != null) {
        PreviewWindow(start = audio["previewStartTime"].toSeconds(), duration = audio["previewDuration"].toSeconds())
    } else {
        PreviewWindow(start = root["_previewStartTime"].toSeconds(), duration = root["_previewDuration"].toSeconds())
    }
}

private fun JsonElement?.toSeconds(): Duration =
    (this as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0 }?.seconds ?: Duration.ZERO
