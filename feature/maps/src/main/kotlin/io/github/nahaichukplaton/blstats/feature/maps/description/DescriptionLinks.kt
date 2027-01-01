package io.github.nahaichukplaton.blstats.feature.maps.description

import java.util.Locale

// Символы, из которых состоит адрес: разрешённые в URL знаки ASCII и буквы с цифрами любых языков. Обратная косая
// черта, кавычки, скобки `<>[]`, эмодзи и невидимые символы сюда не входят, на них адрес кончается.
private const val AddressChars = """[\p{L}\p{M}\p{N}\-._~:/?#@!$&'()*+,;=%]+"""
private val WebAddress = Regex("https?://$AddressChars", RegexOption.IGNORE_CASE)
private val WebAddressInText = Regex("""(?<![\p{L}\p{N}])https?://$AddressChars""", RegexOption.IGNORE_CASE)

private const val SchemeSeparator = "://"
private const val TrailingPunctuation = ".,;:!?'*"

/**
 * После хоста, кроме пробела и конца текста, может стоять только такой знак. Тире сюда не входит: оно похоже на дефис
 * в имени сайта.
 */
private const val ClosingPunctuation = "\"')]}>\u00BB\u203A\u201C\u201D\u2018\u2019\u2026`|\u2022"
private val WebSchemes = setOf("http", "https")
private val AuthorityEnd = charArrayOf('/', '?', '#')
private val Port = Regex("[0-9]{1,5}")

/** Ссылка в описании: [url] открывается, а виден текст с [start] до [end] (не включая). */
internal data class DescriptionLink(val start: Int, val end: Int, val url: String)

/**
 * Ссылки в готовом тексте описания ([plainDescription]). Описание пишут посторонние люди, поэтому ссылкой
 * становится только видимый адрес `http` или `https` с обычным хостом, и открывается ровно то, что видно
 * (см. [webAddressOrNull]). Знаки препинания в конце адреса в ссылку не входят. Адрес, который оборвался внутри хоста
 * на чужом знаке, тоже не ссылка: `discord-invite.com` перед знаком, похожим на точку, и `discord.gg` читаются как один
 * сайт.
 */
internal fun descriptionLinks(text: String): List<DescriptionLink> = WebAddressInText.findAll(text)
    .mapNotNull { match ->
        val visible = match.value.withoutTrailingPunctuation()
        val start = match.range.first
        val url = if (isTornInsideHost(match.value, text.getOrNull(match.range.last + 1))) {
            null
        } else {
            webAddressOrNull(visible)
        }
        url?.let { DescriptionLink(start = start, end = start + visible.length, url = it) }
    }
    .toList()

/**
 * Адрес, который можно открыть, или `null`. Не ссылки:
 * - другие схемы (`javascript:`, `intent:`, `data:`);
 * - адрес с именем пользователя: `https://discord.gg@evil.com` ведёт на `evil.com`, а выглядит как `discord.gg`;
 * - хост без точки или не из латиницы: похожие буквы других алфавитов выдают чужой сайт за известный.
 *
 * Схема приводится к нижнему регистру: фильтры `Intent` сравнивают её с учётом регистра.
 */
internal fun webAddressOrNull(address: String): String? {
    if (!WebAddress.matches(address)) return null
    val scheme = address.substringBefore(SchemeSeparator).lowercase(Locale.ROOT)
    val rest = address.substringAfter(SchemeSeparator)
    val authorityEnd = rest.indexOfAny(AuthorityEnd).let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, authorityEnd)
    val host = authority.substringBefore(':')
    val hasValidPort = host.length == authority.length || Port.matches(authority.substringAfter(':'))
    // `@` в хост не входит, поэтому адрес с именем пользователя отсеивает эта же проверка.
    return if (scheme in WebSchemes && isWebHost(host) && hasValidPort) "$scheme$SchemeSeparator$rest" else null
}

private fun isTornInsideHost(address: String, next: Char?): Boolean {
    val hasEnded = next == null || next.isWhitespace() || next in ClosingPunctuation
    return !hasEnded && address.substringAfter(SchemeSeparator).none { it in AuthorityEnd }
}

private fun isWebHost(host: String): Boolean {
    val labels = host.split('.')
    return labels.size > 1 && labels.all { label ->
        label.isNotEmpty() && !label.startsWith('-') && !label.endsWith('-') && label.all(::isHostChar)
    }
}

private fun isHostChar(char: Char): Boolean =
    char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '-' || char == '_'

/** Закрывающая скобка лишняя, только если в адресе нет пары к ней: `/wiki/A_(b)` остаётся целым. */
private fun String.withoutTrailingPunctuation(): String {
    var unpaired = count { it == ')' } - count { it == '(' }
    return dropLastWhile { char ->
        when (char) {
            ')' -> unpaired-- > 0
            '(' -> {
                unpaired++
                true
            }
            else -> char in TrailingPunctuation
        }
    }
}
