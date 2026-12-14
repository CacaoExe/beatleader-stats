package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

/** Тег разделителя [BlStatsCardDivider]. */
const val CardDividerTag = "cardDivider"

/**
 * Разделитель внутри [BlStatsCard]: линия 1 dp в цвете рамки карточки. Идёт от края до края карточки,
 * даже если форма темы добавляет боковой отступ содержимому.
 */
@Composable
fun BlStatsCardDivider(modifier: Modifier = Modifier) {
    val border = plateBorderStroke(BlStatsTheme.palette)
    val inset = BlStatsTheme.shapes.cardContentInset
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                // Забираем боковой отступ, который `BlStatsCard` положил вокруг содержимого.
                val extra = (inset * 2).roundToPx()
                val width = constraints.maxWidth + extra
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .fillMaxWidth()
            .height(border.width)
            .background(border.brush)
            .testTag(CardDividerTag),
    )
}

@Preview(widthDp = 200, heightDp = 120)
@Composable
private fun BlStatsCardDividerPreview() {
    BlStatsTheme {
        BlStatsBackground {
            BlStatsCard(modifier = Modifier.fillMaxWidth().height(80.dp)) {
                Box(Modifier.height(40.dp))
                BlStatsCardDivider()
            }
        }
    }
}
