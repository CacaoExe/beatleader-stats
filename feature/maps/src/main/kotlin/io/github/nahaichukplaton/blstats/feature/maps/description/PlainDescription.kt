package io.github.nahaichukplaton.blstats.feature.maps.description

// Все шаблоны исключают `<` и `>` внутри тега (`[^<>]*`): так разбор линеен и на длинной строке из `<`.
private val HiddenBlock = Regex(
    """<(script|style)\b[^<>]*>(?:.*?</\1\s*>|.*\z)""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val LineBreakTag = Regex("""<br\b[^<>]*>|</(?:p|div)\s*>|<li\b[^<>]*>""", RegexOption.IGNORE_CASE)

// Тег — имя (`b`, `/p`, `h1`), за которым пробел, `/` или `>`, либо `!`: `<3`, `a < b > c`, `<https://x>` и
// `<user@mail.com>` остаются текстом.
private val AnyTag = Regex("""<(?:/?[a-zA-Z][a-zA-Z0-9]*(?=[\s/>])|!)[^<>]*>""")
private val AnchorTag = Regex("""<(/?)a(?=[\s/>])[^<>]*>""", RegexOption.IGNORE_CASE)
private val Attribute = Regex("""([^\s"'>/=]+)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+)))?""")
private val Entity = Regex("""&(?:#[xX]([0-9a-fA-F]{1,6})|#([0-9]{1,7})|([a-zA-Z][a-zA-Z0-9]{1,9}));""")
private val ExtraBlankLines = Regex("\n{3,}")

// Символы, которых не видно: одни меняют порядок букв на экране, другие рвут адрес посередине. С ними адрес читался бы
// не так, как он есть. U+200D сюда не входит: он склеивает эмодзи.
private val InvisibleCharacters =
    Regex("""[\u202A-\u202E\u2066-\u2069\u200B\u200E\u200F\u061C\u2060\uFEFF\u00AD]""")

private const val AnchorNameLength = 2
private const val OpeningPunctuation = "([{\"'"
private const val ClosingPunctuation = ".,;:!?)]}\"'"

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
 * Описание плейлиста или события как простой текст: `<script>` и `<style>` отбрасываются вместе с содержимым, `<br>`,
 * `</p>`, `</div>` и `<li>` становятся переносом строки, остальные теги пропадают. Вместо `<a href>` остаётся его
 * настоящий адрес, а подпись отбрасывается: она может выдавать чужой сайт за известный. Именованные и числовые
 * HTML-сущности раскрываются один раз (`&amp;lt;` даёт `&lt;`), невидимые символы убираются. Маркеры markdown
 * остаются как есть, лишние пустые строки схлопываются. Для пустого описания — пустая строка.
 */
internal fun plainDescription(raw: String): String {
    var text = HiddenBlock.replace(raw, "")
    text = LineBreakTag.replace(text, "\n")
    text = AnyTag.replace(text) { tag -> if (AnchorTag.matches(tag.value)) tag.value else "" }
    text = InvisibleCharacters.replace(decodeEntities(showAddresses(text)), "")
    val lines = text.lines().joinToString("\n") { it.trim() }
    return ExtraBlankLines.replace(lines, "\n\n").trim()
}

/**
 * Готовый текст для маршрута, вместе с многоточием не длиннее [maxLength]: маршрут попадает в сохранённое состояние
 * приложения, размер которого Android ограничивает. Режет по пробелу, чтобы от адреса не осталась половина: она
 * открывала бы другую страницу.
 */
internal fun limitDescription(text: String, maxLength: Int): String {
    if (text.length <= maxLength) return text
    val cut = text.take(maxLength - 1)
    val lastSpace = cut.indexOfLast(Char::isWhitespace)
    val whole = if (lastSpace > 0) cut.take(lastSpace).trimEnd() else cut.dropLastWhile(Char::isHighSurrogate)
    return "$whole…"
}

/**
 * Заменяет `<a href="адрес">подпись</a>` на адрес. Если адрес нельзя сделать ссылкой ([webAddressOrNull]), остаётся
 * подпись. У незакрытого тега подпись не отличить от остального текста, поэтому она тоже остаётся: подпись — это текст
 * только между открывающим и закрывающим тегом.
 */
private fun showAddresses(text: String): String {
    val tags = AnchorTag.findAll(text).toList()
    if (tags.isEmpty()) return text
    val result = StringBuilder(text.substring(0, tags.first().range.first))
    var afterAddress = false
    tags.forEachIndexed { index, tag ->
        val address = addressOf(tag)
        if (address != null) {
            if (result.isNotEmpty() && !result.last().isWhitespace() && result.last() !in OpeningPunctuation) {
                result.append(' ')
            }
            result.append(address)
            afterAddress = true
        }
        val next = tags.getOrNull(index + 1)
        if (address == null || next == null || !next.isClosingTag()) {
            val following = text.substring(tag.range.last + 1, next?.range?.first ?: text.length)
            if (afterAddress && following.sticksToAddress()) result.append(' ')
            result.append(following)
            if (following.isNotEmpty()) afterAddress = false
        }
    }
    return result.toString()
}

/** Без пробела текст продолжил бы адрес: из `x.y` и `.evil.com` вышел бы другой сайт. Знак в конце слова не мешает. */
private fun String.sticksToAddress(): Boolean {
    val afterPunctuation = trimStart { it in ClosingPunctuation }.firstOrNull()
    return afterPunctuation != null && !afterPunctuation.isWhitespace()
}

/** Адрес открывающего тега `<a>` с нераскрытыми сущностями: их раскроет общий проход. `null`, если это не ссылка. */
private fun addressOf(tag: MatchResult): String? {
    val href = Attribute.findAll(tag.value, startIndex = AnchorNameLength)
        .firstOrNull { it.groupValues[1].equals("href", ignoreCase = true) }
    // Значение лежит в одной из трёх групп: в двойных кавычках, в одинарных или без них.
    val address = href?.groupValues?.drop(2)?.firstOrNull { it.isNotEmpty() }?.trim()
    return address?.takeIf { !tag.isClosingTag() && webAddressOrNull(decodeEntities(it)) != null }
}

private fun MatchResult.isClosingTag(): Boolean = groupValues[1].isNotEmpty()

private fun decodeEntities(text: String): String = Entity.replace(text) { match -> decodeEntity(match) }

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
