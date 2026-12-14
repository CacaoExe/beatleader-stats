package io.github.nahaichukplaton.blstats.feature.settings

import java.util.Locale

private const val BYTES_IN_KILOBYTE = 1024L
private const val BYTES_IN_MEGABYTE = BYTES_IN_KILOBYTE * 1024

enum class SizeUnit { Bytes, Kilobytes, Megabytes }

/** Размер для показа: число в формате языка интерфейса и единица, подпись которой берётся из строк. */
data class FileSize(val unit: SizeUnit, val value: String)

/**
 * Не через `android.text.format.Formatter`: тот берёт единицы из языка системы, и при английском
 * интерфейсе на украинском телефоне получалось «1,7 МБ».
 */
fun fileSize(bytes: Long, locale: Locale): FileSize = when {
    bytes < BYTES_IN_KILOBYTE -> FileSize(SizeUnit.Bytes, bytes.toString())
    bytes < BYTES_IN_MEGABYTE -> FileSize(SizeUnit.Kilobytes, (bytes / BYTES_IN_KILOBYTE).toString())
    else -> FileSize(SizeUnit.Megabytes, String.format(locale, "%.1f", bytes.toDouble() / BYTES_IN_MEGABYTE))
}
