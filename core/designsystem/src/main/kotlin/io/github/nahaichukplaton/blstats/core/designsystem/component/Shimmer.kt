package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

private const val ShimmerDurationMillis = 1200
private const val ShimmerBandWidth = 600f
private const val ShimmerTravel = 2400f
private const val TitleWidthFraction = 0.7f
private const val SubtitleWidthFraction = 0.45f
private const val SkeletonValues = 3

private val SkeletonShape = RoundedCornerShape(6.dp)

/**
 * Бегущий блик для скелетонов загрузки. Один [Shimmer] стоит делить между всеми блоками экрана,
 * чтобы блик шёл по ним синхронно.
 *
 * Положение блика читается только при отрисовке ([ShimmerBox]), поэтому анимация не перекомпоновывает
 * экран, который создал шиммер. Создавай его только там, где заглушки действительно на экране:
 * бесконечная анимация тикает, пока шиммер в композиции.
 */
@Stable
class Shimmer internal constructor(
    private val progress: State<Float>,
    private val base: Color,
    private val highlight: Color,
) {
    /** Кисть для текущего кадра; вызывать только в фазе отрисовки. */
    internal fun brush(): Brush {
        val position = progress.value * ShimmerTravel
        return Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(x = position - ShimmerBandWidth, y = 0f),
            end = Offset(x = position, y = 0f),
        )
    }
}

@Composable
fun rememberShimmer(): Shimmer {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = ShimmerDurationMillis, easing = LinearEasing)),
        label = "shimmer",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val highlight = MaterialTheme.colorScheme.surfaceContainerLow
    return remember(progress, base, highlight) { Shimmer(progress, base, highlight) }
}

/** Прямоугольный блок-заглушка; размер задаётся через [modifier]. */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shimmer: Shimmer = rememberShimmer(),
) {
    Box(
        modifier = modifier.drawWithCache {
            val outline = SkeletonShape.createOutline(size, layoutDirection, this)
            onDrawBehind { drawOutline(outline = outline, brush = shimmer.brush()) }
        },
    )
}

/**
 * Колонка из [count] одинаковых заглушек с одним общим [Shimmer]: блик идёт по ним синхронно.
 * Шиммер создаётся здесь, поэтому колонку показывай, только пока данные грузятся.
 *
 * Если задан [contentDescription], TalkBack читает одно объявление на весь блок, а сами заглушки скрыты.
 * Отступы и тег для тестов передавай через [modifier].
 */
@Composable
fun SkeletonList(
    count: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    skeleton: @Composable (Shimmer) -> Unit,
) {
    val shimmer = rememberShimmer()
    val semantics = if (contentDescription != null) {
        Modifier.clearAndSetSemantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Column(
        modifier = modifier.then(semantics),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) { skeleton(shimmer) }
    }
}

/**
 * Заглушка строки игрока в поиске и подписках (`:feature:search`): карточка со свечением, блок на месте
 * аватара, две строки текста и значение справа.
 *
 * Для скоров нужна [ScorePlateSkeleton].
 */
@Composable
fun ScoreCardSkeleton(
    modifier: Modifier = Modifier,
    shimmer: Shimmer = rememberShimmer(),
) {
    BlStatsCard(modifier = modifier, glow = true) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShimmerBox(modifier = Modifier.size(56.dp), shimmer = shimmer)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(TitleWidthFraction)
                        .height(16.dp),
                    shimmer = shimmer,
                )
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(SubtitleWidthFraction)
                        .height(12.dp),
                    shimmer = shimmer,
                )
            }
            ShimmerBox(
                modifier = Modifier
                    .width(56.dp)
                    .height(16.dp),
                shimmer = shimmer,
            )
        }
    }
}

/**
 * Заглушка на месте [ScoreCard], пока список скоров грузится: плашка с шапкой, разделителем и рядом цифр.
 *
 * Отдельно от [ScoreCardSkeleton]: ту показывают поиск и подписки.
 */
@Composable
fun ScorePlateSkeleton(
    modifier: Modifier = Modifier,
    shimmer: Shimmer = rememberShimmer(),
) {
    BlStatsCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScoreCardPadding),
            horizontalArrangement = Arrangement.spacedBy(ScoreCardCoverSpacing),
        ) {
            ShimmerBox(modifier = Modifier.size(56.dp), shimmer = shimmer)
            // Название, авторы и значок сложности: вместе они той же высоты, что и в карточке.
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(TitleWidthFraction)
                        .height(16.dp),
                    shimmer = shimmer,
                )
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(SubtitleWidthFraction)
                        .height(12.dp),
                    shimmer = shimmer,
                )
                ShimmerBox(
                    modifier = Modifier
                        .width(96.dp)
                        .height(20.dp),
                    shimmer = shimmer,
                )
            }
        }
        BlStatsCardDivider()
        // Точность, PP и ошибки.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ScoreCardPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(SkeletonValues) {
                ShimmerBox(
                    modifier = Modifier
                        .width(56.dp)
                        .height(20.dp),
                    shimmer = shimmer,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SkeletonsPreview() {
    BlStatsTheme {
        Surface {
            val shimmer = rememberShimmer()
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScorePlateSkeleton(shimmer = shimmer)
                ScoreCardSkeleton(shimmer = shimmer)
            }
        }
    }
}
