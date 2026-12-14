package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import kotlin.math.roundToInt

/** Тег нажимаемой области [BlStatsCardAction]. */
internal const val CardActionTag = "cardAction"

/** Тег разделителя [BlStatsCardAction]. */
const val CardActionDividerTag = "cardActionDivider"

private val ActionMinHeight = 32.dp

/** Длительность раскрытия и сворачивания секции, мс. Верхняя часть карточки анимирует отступ за то же время. */
const val CardActionAnimationMillis = 600

private const val CardActionTextDelayMillis = 300
private const val CardActionTextFadeMillis = 300

/** Одна и та же кривая для высоты секции и отступа над ней, чтобы они двигались синхронно. */
fun <T> cardActionSpec(): TweenSpec<T> = tween(CardActionAnimationMillis, easing = FastOutSlowInEasing)

/** Откуда «проезжает» полоса при появлении (и куда уезжает при скрытии); учитывает направление текста. */
enum class CardActionSweep { FromStart, FromEnd }

/**
 * Нижняя секция карточки: полоса-разделитель в цвете рамки карточки и под ней текстовое действие
 * (без заливки и рамки, обычный текст) на всю ширину. Ставится последним элементом содержимого [BlStatsCard]:
 * полоса идёт от края до края карточки, даже если форма темы добавляет боковой отступ содержимому.
 * Область нажатия не ниже 32 dp (компактная секция).
 */
@Composable
fun BlStatsCardAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    sweep: CardActionSweep = CardActionSweep.FromStart,
) {
    val border = plateBorderStroke(BlStatsTheme.palette)
    val inset = BlStatsTheme.shapes.cardContentInset
    // Начальное состояние берётся из первого `visible`: уже показанная секция при первом показе не анимируется.
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.layout { measurable, constraints ->
            // Забираем боковой отступ, который `BlStatsCard` положил вокруг содержимого. Растягиваем
            // контейнер анимации, а не его содержимое: иначе обрезка при раскрытии срежет края полосы.
            val extra = (inset * 2).roundToPx()
            val width = constraints.maxWidth + extra
            val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
        },
        enter = expandVertically(animationSpec = cardActionSpec(), expandFrom = Alignment.Top),
        exit = shrinkVertically(animationSpec = cardActionSpec(), shrinkTowards = Alignment.Top),
    ) {
        Column {
            // Доля видимой ширины полосы идёт по переходу AnimatedVisibility: он держит содержимое и на выходе.
            // Если секция видна с самого начала, переход стартует в Visible и полоса сразу полная.
            val fraction by transition.animateFloat(
                transitionSpec = { cardActionSpec() },
                label = "cardActionDividerFraction",
            ) { state -> if (state == EnterExitState.Visible) 1f else 0f }
            Box(
                modifier = Modifier.fillMaxWidth().height(border.width),
                contentAlignment = if (sweep == CardActionSweep.FromStart) Alignment.TopStart else Alignment.TopEnd,
            ) {
                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val width = (constraints.maxWidth * fraction).roundToInt()
                            val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                            layout(width, placeable.height) { placeable.place(0, 0) }
                        }
                        .background(border.brush)
                        .testTag(CardActionDividerTag),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = ActionMinHeight)
                    .animateEnterExit(
                        // Текст проявляется, когда место под него уже освободилось, и гаснет первым.
                        enter = fadeIn(tween(CardActionTextFadeMillis, delayMillis = CardActionTextDelayMillis)),
                        exit = fadeOut(tween(CardActionTextFadeMillis)),
                    )
                    .testTag(CardActionTag)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Normal,
                    fontStyle = FontStyle.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(widthDp = 200, heightDp = 160)
@Composable
private fun BlStatsCardActionPreview() {
    BlStatsTheme {
        BlStatsBackground {
            BlStatsCard(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                Text("Player", modifier = Modifier.padding(12.dp))
                BlStatsCardAction(text = "View Profile", onClick = {})
            }
        }
    }
}
