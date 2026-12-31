package io.github.nahaichukplaton.blstats.feature.maps.description

import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import io.github.nahaichukplaton.blstats.feature.maps.R

private const val CollapsedLines = 6

/**
 * Описание, как на странице клана: свёрнуто до [CollapsedLines] строк, кнопка «Show more» появляется, только
 * если текст не влез. Пока он свёрнут, адрес, который не виден целиком, не нажимается: по его началу не понять, чей это
 * сайт. Раскрытый текст остаётся раскрытым, когда шапка уходит за край списка и при повороте.
 */
@Composable
internal fun DescriptionText(description: String, onOpenLink: (url: String) -> Unit) {
    var expanded by rememberSaveable(description) { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyMedium
    BoxWithConstraints {
        val collapsed = rememberCollapsedText(description, style, constraints.maxWidth)
        val shown = collapsed.takeUnless { expanded }
        Column {
            Text(
                text = withLinks(description, visibleEnd = shown?.end ?: description.length, onOpenLink = onOpenLink),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = shown?.lines ?: Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            if (collapsed != null) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.maps_show_less else R.string.maps_show_more))
                }
            }
        }
    }
}

/** Свёрнутый текст: сколько строк видно и где кончается видимая часть. */
private class CollapsedText(val lines: Int, val end: Int)

/**
 * `null`, если текст помещается целиком. Пустые строки в конце видимой части отбрасываются: иначе многоточие стояло бы
 * одно в пустой строке.
 */
@Composable
private fun rememberCollapsedText(text: String, style: TextStyle, width: Int): CollapsedText? {
    val measurer = rememberTextMeasurer()
    return remember(measurer, text, style, width) {
        fun measure(lines: Int) = measurer.measure(
            text = text,
            style = style,
            overflow = TextOverflow.Ellipsis,
            maxLines = lines,
            constraints = Constraints(maxWidth = width),
        )

        val full = measure(CollapsedLines)
        if (!full.hasVisualOverflow) return@remember null
        val lastWithText = (full.lineCount - 1 downTo 0).firstOrNull { line ->
            text.substring(full.getLineStart(line), full.getLineEnd(line, visibleEnd = true)).isNotBlank()
        } ?: 0
        val shown = measure(lastWithText + 1)
        CollapsedText(lines = lastWithText + 1, end = shown.getLineEnd(lastWithText, visibleEnd = true))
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
