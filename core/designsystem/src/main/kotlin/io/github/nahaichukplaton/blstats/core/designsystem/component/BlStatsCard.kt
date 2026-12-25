package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ChamferShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.DuskPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PanelBlack
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes

/** Конец левого свечения и начало правого: между ними чёрный центр карточки. */
internal const val GlowStartEnd = 0.35f
private const val GlowEndStart = 0.65f

private const val PreviewFontScale = 2f
private const val PreviewWideWidthDp = 840
private val PreviewTallCardHeight = 120.dp

/**
 * Карточка дизайн-системы. Все карточки приложения рисуются через неё, а не через Material `Card`.
 *
 * @param onClick нажатие на карточку; без него карточка не кликабельна. Семантику `mergeDescendants`
 * для некликабельной карточки вызывающий код задаёт сам через [modifier].
 * @param glow `true` — плашка из макета для строк игроков в поиске и их заглушки: чёрная, с цветным
 * свечением слева и справа (у Saber красным и синим), наклон 8° из макета не воспроизводится;
 * `false` — плашка в стиле плиток «Главной» ([blStatsPlate]): полупрозрачная градиентная заливка кнопки,
 * рамка градиентом акцентов, форма `tileShape`. Так выглядят и карточки уровня в сравнении и профиле.
 */
@Composable
fun BlStatsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    glow: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = BlStatsTheme.palette
    // Плашка без свечения рисуется как плитка «Главной»: форма tileShape, а не cardShape.
    val cardShape = if (glow) BlStatsTheme.shapes.cardShape else BlStatsTheme.shapes.tileShape
    val inset = BlStatsTheme.shapes.cardContentInset
    // Без отступа содержимое кладём как есть, чтобы раскладка остальных форм не менялась.
    val inner: @Composable ColumnScope.() -> Unit = if (inset == 0.dp) {
        content
    } else {
        { Column(Modifier.padding(horizontal = inset)) { content() } }
    }
    val contentColor = MaterialTheme.colorScheme.onSurface
    val cardModifier: Modifier
    val colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = contentColor)
    if (glow) {
        // Свечение рисуется в модификаторе под прозрачной заливкой Card: так оно не зависит от
        // размера содержимого и ничего не меняет в раскладке и семантике.
        cardModifier = modifier
            .clip(cardShape)
            .background(PanelBlack)
            .drawBehind {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to palette.cardGlowStart,
                        GlowStartEnd to Color.Transparent,
                        GlowEndStart to Color.Transparent,
                        1f to palette.cardGlowEnd,
                    ),
                )
            }
    } else {
        // Заливка и рамка рисуются в модификаторе, Card остаётся прозрачным: так плашка совпадает с HomeTile.
        cardModifier = modifier.blStatsPlate(palette, cardShape)
    }
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = cardModifier,
            shape = cardShape,
            colors = colors,
            border = null,
            content = inner,
        )
    } else {
        Card(modifier = cardModifier, shape = cardShape, colors = colors, border = null, content = inner)
    }
}

@Composable
private fun PreviewLabel(text: String) {
    Text(text = text, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun PreviewCards() {
    BlStatsBackground {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BlStatsCard(modifier = Modifier.fillMaxWidth(), glow = true) {
                PreviewLabel("Glow card")
            }
            BlStatsCard(modifier = Modifier.fillMaxWidth(), onClick = {}) {
                PreviewLabel("Plate card (like a home tile)")
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun BlStatsCardPreview() {
    BlStatsTheme { PreviewCards() }
}

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun BlStatsCardDuskPreview() {
    BlStatsTheme(palette = DuskPalette) { PreviewCards() }
}

@Preview(widthDp = 360, heightDp = 400, fontScale = PreviewFontScale)
@Composable
private fun BlStatsCardLargeFontPreview() {
    BlStatsTheme { PreviewCards() }
}

@Preview(widthDp = PreviewWideWidthDp, heightDp = 400)
@Composable
private fun BlStatsCardWidePreview() {
    BlStatsTheme { PreviewCards() }
}

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun BlStatsCardRoundedPreview() {
    BlStatsTheme(shapes = RoundedShapes) { PreviewCards() }
}

@Preview(widthDp = 360, heightDp = 560)
@Composable
private fun BlStatsCardPillPreview() {
    BlStatsTheme(shapes = PillShapes) {
        BlStatsBackground {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BlStatsCard(modifier = Modifier.fillMaxWidth(), glow = true) { PreviewLabel("Short glow") }
                BlStatsCard(modifier = Modifier.fillMaxWidth()) { PreviewLabel("Short plain") }
                BlStatsCard(modifier = Modifier.fillMaxWidth().height(PreviewTallCardHeight), glow = true) {
                    PreviewLabel("Tall glow")
                }
                BlStatsCard(modifier = Modifier.fillMaxWidth().height(PreviewTallCardHeight)) {
                    PreviewLabel("Tall plain")
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun BlStatsCardChamferPreview() {
    BlStatsTheme(shapes = ChamferShapes) { PreviewCards() }
}
