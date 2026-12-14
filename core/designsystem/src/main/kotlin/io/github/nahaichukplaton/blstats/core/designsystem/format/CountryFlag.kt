package io.github.nahaichukplaton.blstats.core.designsystem.format

private const val CountryCodeLength = 2
private const val RegionalIndicatorA = 0x1F1E6

/**
 * Эмодзи-флаг по двухбуквенному коду страны (`UA` → 🇺🇦).
 *
 * Для всего остального (пустая строка, `not set`, трёхбуквенные коды) возвращает пустую строку.
 */
fun countryFlagEmoji(countryCode: String): String {
    val code = countryCode.trim().uppercase()
    val valid = code.length == CountryCodeLength && code.all { it in 'A'..'Z' }
    return if (valid) {
        code.map { String(Character.toChars(RegionalIndicatorA + (it - 'A'))) }.joinToString(separator = "")
    } else {
        ""
    }
}
