package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.badgeFill
import io.github.nahaichukplaton.blstats.core.designsystem.theme.contrastRatio

private const val MinContrast = 4.5f
private const val LightenStep = 0.05f
private const val CompactScale = 0.82f
private val CompactHorizontalPadding = 5.dp
private val CompactVerticalPadding = 1.5.dp

/**
 * Осветляет [color] к белому, пока контраст с [background] не достигнет [MinContrast].
 * Уже читаемый цвет возвращается без изменений.
 */
internal fun readableOn(color: Color, background: Color): Color {
    var result = color
    var amount = 0f
    while (contrastRatio(result, background) < MinContrast && amount < 1f) {
        amount = (amount + LightenStep).coerceAtMost(1f)
        result = lerp(color, Color.White, amount)
    }
    return result
}

/**
 * Тег клана: плашка с непрозрачной заливкой цвета клана и текстом, читаемым на ней.
 *
 * @param compact уменьшенный вид (шрифт и поля примерно на 18%) для тесных строк.
 */
@Composable
fun ClanTag(tag: String, color: Color?, modifier: Modifier = Modifier, compact: Boolean = false) {
    val clanColor = color ?: MaterialTheme.colorScheme.primary
    val fill = badgeFill(clanColor)
    val textColor = readableOn(clanColor, fill)
    Text(
        text = tag,
        modifier = modifier
            .background(color = fill, shape = RoundedCornerShape(4.dp))
            .padding(
                horizontal = if (compact) CompactHorizontalPadding else 6.dp,
                vertical = if (compact) CompactVerticalPadding else 2.dp,
            ),
        style = if (compact) {
            val base = MaterialTheme.typography.labelMedium
            base.copy(fontSize = base.fontSize * CompactScale, lineHeight = base.lineHeight * CompactScale)
        } else {
            MaterialTheme.typography.labelMedium
        },
        fontWeight = FontWeight.Medium,
        color = textColor,
        maxLines = 1,
    )
}
