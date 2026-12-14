package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.missesText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.Score

/** Отступы шапки и ряда цифр карточки — как у карточки уровня в сравнении; их повторяет заглушка. */
internal val ScoreCardPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** Просвет между обложкой и названием. */
internal val ScoreCardCoverSpacing = 8.dp

/** Наименьший просвет между соседними значениями. */
private val ValueSpacing = 8.dp

private const val PreviewFontScale = 2f

/**
 * Карточка скора для списков: сверху обложка, карта, авторы, сложность и модификаторы, под разделителем
 * точность, PP и FC либо число ошибок.
 *
 * PP не показывается у скоров на нерейтинговых картах (там он равен нулю).
 *
 * @param onClick нажатие на карточку; без него карточка не кликабельна.
 * @param detail строка под цифрами: значение сортировки, которого нет на карточке.
 */
@Composable
fun ScoreCard(
    score: Score,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    detail: String? = null,
) {
    val content: @Composable ColumnScope.() -> Unit = {
        ScoreHeader(score)
        BlStatsCardDivider()
        ScoreNumbers(score, detail)
    }
    if (onClick != null) {
        BlStatsCard(onClick = onClick, modifier = modifier, content = content)
    } else {
        // Нажимаемая карточка объединяет содержимое сама, обычной это нужно сказать явно.
        BlStatsCard(modifier = modifier.semantics(mergeDescendants = true) {}, content = content)
    }
}

@Composable
private fun ScoreHeader(score: Score) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(ScoreCardPadding),
        horizontalArrangement = Arrangement.spacedBy(ScoreCardCoverSpacing),
    ) {
        MapCover(coverUrl = score.map.coverUrl, mapName = score.map.name, decorative = true)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = score.map.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.ds_map_credits, score.map.author, score.map.mapper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Модификаторы, которым нет места рядом со значком, уходят под него: обрезанный список
            // сошёл бы за полный.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                DifficultyBadge(difficulty = score.difficulty)
                if (score.modifiers.isNotEmpty()) {
                    Text(
                        text = score.modifiers.joinToString(separator = " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Точность, PP и ошибки в один ряд; под ним деталь сортировки.
 *
 * Значения не сжимаются и не рвутся: то, что не помещается в ряд, переносится целиком.
 */
@Composable
private fun ScoreNumbers(score: Score, detail: String?) {
    val locale = currentLocale()
    // Стили те же, что у рядов карточки сравнения.
    val accuracyStyle = MaterialTheme.typography.bodyMedium.tabularNumbers()
    val statsStyle = MaterialTheme.typography.labelSmall.tabularNumbers()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(ScoreCardPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = ScoreValuesArrangement,
        ) {
            ScoreValue(
                text = formatAccuracy(score.accuracy, locale),
                style = accuracyStyle,
                modifier = Modifier.alignByBaseline(),
            )
            if (score.pp > 0) {
                ScoreValue(
                    text = stringResource(R.string.ds_pp_value, formatDecimal(score.pp, locale)),
                    style = statsStyle,
                    modifier = Modifier.alignByBaseline(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (score.fullCombo) {
                val fullCombo = stringResource(R.string.ds_full_combo_description)
                ScoreValue(
                    text = stringResource(R.string.ds_full_combo),
                    style = statsStyle,
                    modifier = Modifier
                        .alignByBaseline()
                        .semantics { contentDescription = fullCombo },
                    color = BlStatsTheme.extendedColors.positive,
                )
            } else {
                ScoreValue(
                    text = missesText(score.mistakes),
                    style = statsStyle,
                    modifier = Modifier.alignByBaseline(),
                    color = BlStatsTheme.extendedColors.negative,
                )
            }
        }
        if (detail != null) {
            Text(
                text = detail,
                modifier = Modifier.align(Alignment.End),
                style = statsStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScoreValue(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Text(text = text, modifier = modifier, style = style, color = color, softWrap = false)
}

/**
 * Первое значение ряда у начала, последнее у конца, среднее — по центру карточки, а если центр занят
 * соседом, сдвинуто от него ровно настолько, насколько нужно. Значение, перенесённое одно, стоит у начала.
 */
private object ScoreValuesArrangement : Arrangement.Horizontal {
    override val spacing: Dp = ValueSpacing

    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray,
    ) {
        val gap = spacing.roundToPx()
        sizes.forEachIndexed { index, size ->
            val start = when (index) {
                0 -> 0
                sizes.lastIndex -> totalSize - size
                else -> maxOf(sizes.first() + gap, minOf((totalSize - size) / 2, totalSize - sizes.last() - gap - size))
            }
            outPositions[index] = if (layoutDirection == LayoutDirection.Ltr) start else totalSize - start - size
        }
    }
}

@Composable
private fun PreviewScoreCards() {
    BlStatsBackground {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScoreCard(score = PreviewData.rankedFullCombo, onClick = {})
            ScoreCard(score = PreviewData.rankedWithMisses)
            ScoreCard(score = PreviewData.unrankedLongTitle)
            ScoreCard(score = PreviewData.rankedWithMisses, detail = "#3 on the map")
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ScoreCardPreview() {
    BlStatsTheme { PreviewScoreCards() }
}

@Preview(widthDp = 360, heightDp = 800, fontScale = PreviewFontScale)
@Composable
private fun ScoreCardLargeFontPreview() {
    BlStatsTheme { PreviewScoreCards() }
}
