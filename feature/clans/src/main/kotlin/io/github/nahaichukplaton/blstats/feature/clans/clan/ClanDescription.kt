package io.github.nahaichukplaton.blstats.feature.clans.clan

// Все шаблоны исключают `<` и `>` внутри тега (`[^<>]*`): так разбор линеен и на длинной строке из `<`.
private val HiddenBlock = Regex(
    """<(script|style)\b[^<>]*>(?:.*?</\1\s*>|.*\z)""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val LineBreakTag = Regex("""<br\b[^<>]*>|</(?:p|div)\s*>|<li\b[^<>]*>""", RegexOption.IGNORE_CASE)

// Тег — имя (`b`, `/p`, `h1`), за которым пробел, `/` или `>`, либо `!`: `<3`, `a < b > c`, `<https://x>` и
// `<user@mail.com>` остаются текстом.
private val AnyTag = Regex("""<(?:/?[a-zA-Z][a-zA-Z0-9]*(?=[\s/>])|!)[^<>]*>""")
private val Entity = Regex("""&(?:#[xX]([0-9a-fA-F]{1,6})|#([0-9]{1,7})|([a-zA-Z][a-zA-Z0-9]{1,9}));""")
private val ExtraBlankLines = Regex("\n{3,}")

private val NamedEntities = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to " ",
    "lsquo" to "\u2018",
    "rsquo" to "\u2019",
    "ldquo" to "\u201C",
    "rdquo" to "\u201D",
    "ndash" to "\u2013",
    "mdash" to "\u2014",
    "hellip" to "\u2026",
    "bull" to "\u2022",
    "middot" to "\u00B7",
    "copy" to "\u00A9",
)

private const val MaxCodePoint = 0x10FFFF
private const val SurrogateStart = 0xD800
private const val SurrogateEnd = 0xDFFF
private const val HexRadix = 16

/**
 * Описание клана как простой текст: `<script>` и `<style>` отбрасываются вместе с содержимым, `<br>`, `</p>`,
 * `</div>` и `<li>` становятся переносом строки, остальные теги пропадают. Именованные и числовые HTML-сущности
 * раскрываются один раз (`&amp;lt;` даёт `&lt;`). Маркеры markdown остаются как есть, лишние пустые строки
 * схлопываются. Для пустого описания — пустая строка.
 */
internal fun plainDescription(raw: String): String {
    var text = HiddenBlock.replace(raw, "")
    text = LineBreakTag.replace(text, "\n")
    text = AnyTag.replace(text, "")
    text = Entity.replace(text) { match -> decodeEntity(match) }
    val lines = text.lines().joinToString("\n") { it.trim() }
    return ExtraBlankLines.replace(lines, "\n\n").trim()
}

/** Значение сущности; неизвестную или некорректную оставляет как есть. */
private fun decodeEntity(match: MatchResult): String {
    val (hex, decimal, name) = match.destructured
    return when {
        name.isNotEmpty() -> NamedEntities[name] ?: match.value
        else -> {
            val code = if (hex.isNotEmpty()) hex.toIntOrNull(HexRadix) else decimal.toIntOrNull()
            if (code != null && code in 1..MaxCodePoint && code !in SurrogateStart..SurrogateEnd) {
                String(Character.toChars(code))
            } else {
                match.value
            }
        }
    }
}
