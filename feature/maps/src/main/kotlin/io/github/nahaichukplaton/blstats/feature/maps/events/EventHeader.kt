package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.map.StackedFontScale

private const val DescriptionCollapsedLines = 6
private val CoverSize = 112.dp

/** Шапка события в том же виде, что у страницы карты, и описание под ней. */
@Composable
internal fun EventHeader(state: EventUiState, onOpenLink: (url: String) -> Unit, modifier: Modifier = Modifier) {
    val cover: @Composable () -> Unit = {
        MapCover(coverUrl = state.imageUrl, mapName = state.name, size = CoverSize, decorative = true)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (LocalDensity.current.fontScale >= StackedFontScale) {
            cover()
            HeaderText(state)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                cover()
                HeaderText(state, Modifier.weight(1f))
            }
        }
        if (state.description.isNotEmpty()) DescriptionText(state.description, onOpenLink)
    }
}

@Composable
private fun HeaderText(state: EventUiState, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = state.name,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (state.endsAt != null) {
            Text(
                text = eventDateText(state.endsAt, state.now),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Описание, как на странице клана: свёрнуто до [DescriptionCollapsedLines] строк, кнопка «Show more» появляется, только
 * если текст не влез. Пока он свёрнут, адрес, который не виден целиком, не нажимается: по его началу не понять, чей это
 * сайт. Раскрытый текст остаётся раскрытым, когда шапка уходит за край списка и при повороте.
 */
@Composable
private fun DescriptionText(description: String, onOpenLink: (url: String) -> Unit) {
    var expanded by rememberSaveable(description) { mutableStateOf(false) }
    // Где кончается видимая часть свёрнутого текста; `null` — он виден целиком.
    var collapsedEnd by rememberSaveable(description) { mutableStateOf<Int?>(null) }
    Column {
        Text(
            text = withLinks(
                description = description,
                visibleEnd = collapsedEnd.takeUnless { expanded } ?: description.length,
                onOpenLink = onOpenLink,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else DescriptionCollapsedLines,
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
        if (collapsedEnd != null) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.event_show_less else R.string.event_show_more))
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
