package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

private val MenuShape = RoundedCornerShape(12.dp)
private val MenuBorderWidth = 1.dp

/** Рамка ярче, чем у карточек (40%): меню всплывает поверх них и должно от них отделяться. */
private const val MenuBorderAlpha = 0.7f

/**
 * Выпадающее меню дизайн-системы: плашка в стиле карточек с рамкой из цветов палитры (у Saber красный →
 * синий). Все меню приложения открываются через него, а не через Material `DropdownMenu`. Пункты —
 * обычные `DropdownMenuItem`.
 */
@Composable
fun BlStatsDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = BlStatsTheme.palette
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = MenuShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            MenuBorderWidth,
            Brush.horizontalGradient(
                listOf(
                    palette.accentStart.copy(alpha = MenuBorderAlpha),
                    palette.accentEnd.copy(alpha = MenuBorderAlpha),
                ),
            ),
        ),
        content = content,
    )
}

@Preview(widthDp = 360, heightDp = 240)
@Composable
private fun BlStatsDropdownMenuPreview() {
    BlStatsTheme {
        BlStatsBackground {
            Box(modifier = Modifier.padding(32.dp)) {
                BlStatsDropdownMenu(expanded = true, onDismissRequest = {}) {
                    DropdownMenuItem(text = { Text(text = "Accuracy difference") }, onClick = {})
                    DropdownMenuItem(text = { Text(text = "Map name") }, onClick = {})
                }
            }
        }
    }
}
