package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import io.github.nahaichukplaton.blstats.feature.maps.R

private const val CollapsedLines = 6
private const val Ellipsis = '…'

/**
 * Самое длинное описание в маршруте. Аргументы экрана попадают в сохранённое состояние приложения, а его размер
 * ограничен системой. У избранных плейлистов описание не длиннее 357 символов (31.12.2026).
 */
internal const val MaxRouteDescriptionLength = 2_000

// Символы, которых не видно: одни меняют порядок букв на экране, другие рвут адрес посередине. U+200D сюда не входит:
// он склеивает эмодзи. Тот же набор — в описании клана.
private val InvisibleCharacters =
    Regex("""[\u202A-\u202E\u2066-\u2069\u200B\u200E\u200F\u061C\u2060\uFEFF\u00AD]""")

/** Описание для показа: без невидимых символов и пробелов по краям. */
internal fun cleanDescription(raw: String): String = InvisibleCharacters.replace(raw, "").trim()

/**
 * Описание для маршрута, не длиннее [MaxRouteDescriptionLength]. Обрезается по пробелу: от разрезанного адреса осталась
 * бы ссылка на другой сайт.
 */
internal fun routeDescription(description: String): String {
    if (description.length <= MaxRouteDescriptionLength) return description
    val head = description.take(MaxRouteDescriptionLength - 1)
    val space = head.indexOfLast(Char::isWhitespace)
    val whole = if (space > 0) head.take(space).trimEnd() else head.dropLastWhile(Char::isHighSurrogate)
    return whole + Ellipsis
}

/**
 * Описание, как на странице клана: свёрнуто до [CollapsedLines] строк, кнопка появляется, только если текст не влез.
 * Пока он свёрнут, адрес, который не виден целиком, не нажимается: по его началу не понять, чей это сайт.
 */
@Composable
internal fun PlaylistDescription(description: String, onOpenLink: (url: String) -> Unit) {
    // Шапка — строка списка: без сохранения текст сворачивался бы, когда она уходит с экрана.
    var expanded by rememberSaveable(description) { mutableStateOf(false) }
    // Где кончается видимая часть свёрнутого текста; `null` — он виден целиком.
    var collapsedEnd by remember(description) { mutableStateOf<Int?>(null) }
    Column {
        Text(
            text = withLinks(
                description = description,
                visibleEnd = collapsedEnd.takeUnless { expanded } ?: description.length,
                onOpenLink = onOpenLink,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else CollapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                if (!expanded) {
                    collapsedEnd = if (layout.hasVisualOverflow) {
                        layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
                    } else {
                        null
                    }
                }
            },
        )
        if (expanded || collapsedEnd != null) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.playlist_show_less else R.string.playlist_show_more))
            }
        }
    }
}

/** Описание со ссылками, которые целиком видны до [visibleEnd]; TalkBack находит их сам, по разметке текста. */
@Composable
private fun withLinks(description: String, visibleEnd: Int, onOpenLink: (url: String) -> Unit): AnnotatedString {
    val currentOnOpenLink by rememberUpdatedState(onOpenLink)
    val color = MaterialTheme.colorScheme.primary
    return remember(description, visibleEnd, color) {
        val styles = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline))
        buildAnnotatedString {
            append(description)
            descriptionLinks(description).filter { it.end <= visibleEnd }.forEach { link ->
                addLink(
                    LinkAnnotation.Clickable(tag = link.url, styles = styles) { currentOnOpenLink(link.url) },
                    start = link.start,
                    end = link.end,
                )
            }
        }
    }
}
