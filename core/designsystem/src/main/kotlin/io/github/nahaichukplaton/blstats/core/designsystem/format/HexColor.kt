package io.github.nahaichukplaton.blstats.core.designsystem.format

import androidx.compose.ui.graphics.Color

private const val HexRadix = 16
private const val RgbDigits = 6
private const val RgbaDigits = 8
private const val OpaqueAlpha = 0xFF000000

/**
 * Разбирает цвет вида `#ffdd00` (цвет клана в BeatLeader). Решётка необязательна.
 *
 * Восьмизначная запись читается как `RRGGBBAA`, альфа отбрасывается: цвет всегда непрозрачный.
 * Для `null` и строк другого формата возвращает `null`.
 */
fun parseHexColor(hex: String?): Color? {
    val digits = hex?.trim()?.removePrefix("#").orEmpty()
    val lengthOk = digits.length == RgbDigits || digits.length == RgbaDigits
    val valid = lengthOk && digits.all { it.digitToIntOrNull(HexRadix) != null }
    return if (valid) Color(OpaqueAlpha or digits.take(RgbDigits).toLong(HexRadix)) else null
}
