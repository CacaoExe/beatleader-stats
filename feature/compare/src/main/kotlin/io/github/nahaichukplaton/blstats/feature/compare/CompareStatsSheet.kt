package io.github.nahaichukplaton.blstats.feature.compare

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.blStatsPlate
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.ZoneId
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private val SheetSidePadding = 16.dp

/** Обложка в шапке окна: крупнее, чем 48 dp на карточке, шапка окна просторнее. */
private val CoverSize = 64.dp

/** Тег обложки в шапке окна. */
internal const val SheetCoverTag = "sheetCover"

private val HandleWidth = 40.dp
private val HandleHeight = 4.dp
private val HandleCorner = 2.dp

/** Насколько форма окна продлена вниз за экран: срезы и скругления нижних углов остаются за краем. */
private val SheetShapeExtension = 64.dp

/**
 * Форма окна: верхние углы как у карточек темы, нижние уходят за экран. Окно стоит у нижнего края экрана,
 * и срезанные или скруглённые нижние углы выглядели бы дыркой.
 */
private class ExtendedBottomShape(private val base: Shape, private val extension: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        base.createOutline(
            Size(size.width, size.height + with(density) { extension.toPx() }),
            layoutDirection,
            density,
        )

    override fun equals(other: Any?): Boolean =
        other is ExtendedBottomShape && other.base == base && other.extension == extension

    override fun hashCode(): Int = 31 * base.hashCode() + extension.hashCode()
}

/**
 * Окно сравнения уровня: панель снизу, закрывается свайпом вниз и кнопкой «назад».
 *
 * Фон — чёрный, поверх него заливка и рамка плашки темы (`blStatsPlate`), сверху ручка в цвете акцентов.
 * Стандартные цвета Material здесь не нужны: окно берёт всё из `BlStatsTheme`.
 *
 * @param onDismiss окно закрыто свайпом или кнопкой «назад».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompareStatsSheet(
    map: MapComparison,
    nameA: String,
    nameB: String,
    onDismiss: () -> Unit,
) {
    val palette = BlStatsTheme.palette
    val cardShape = BlStatsTheme.shapes.cardShape
    val shape = remember(cardShape) { ExtendedBottomShape(cardShape, SheetShapeExtension) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = shape,
        containerColor = Color.Black,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        Column(modifier = Modifier.blStatsPlate(palette, shape)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(HandleWidth, HandleHeight)
                    .clip(RoundedCornerShape(HandleCorner))
                    .background(Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd))),
            )
            CompareStatsContent(
                map = map,
                nameA = nameA,
                nameB = nameB,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * Содержимое окна: название и сложность, ники над столбцами, строки показателей.
 * Прокручивается, если не помещается.
 *
 * У стороны, которая карту не играла, во всех строках прочерки. Лучшее значение строки зелёное и
 * жирное (см. [betterSide]).
 */
@Composable
internal fun CompareStatsContent(
    map: MapComparison,
    nameA: String,
    nameB: String,
    modifier: Modifier = Modifier,
) {
    val inset = BlStatsTheme.shapes.cardContentInset
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SheetSidePadding + inset),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MapHeader(map = map)
        StatLine(
            label = null,
            valueA = nameA,
            valueB = nameB,
            better = null,
            description = null,
            bold = true,
        )
        val palette = BlStatsTheme.palette
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd))),
        )
        visibleStatRows(map.scoreA, map.scoreB).forEach { row ->
            val valueA = row.value(map.scoreA)
            val valueB = row.value(map.scoreB)
            val label = stringResource(row.labelRes())
            val description = stringResource(R.string.compare_stat_row_description, label, nameA, valueA, nameB, valueB)
            StatLine(
                label = label,
                valueA = valueA,
                valueB = valueB,
                better = row.betterSide(map.scoreA, map.scoreB),
                description = description,
            )
        }
        Box(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/**
 * Строка таблицы: значение игрока A, подпись, значение игрока B; всё по центру своего столбца, столбцы игроков
 * одной ширины, подпись в середине.
 * Для TalkBack строка читается целиком [description]: на экране столбцы различаются только местом.
 */
@Composable
private fun StatLine(
    label: String?,
    valueA: String,
    valueB: String,
    better: ComparisonSide?,
    description: String?,
    bold: Boolean = false,
) {
    val semantics = if (description != null) {
        Modifier.clearAndSetSemantics { contentDescription = description }
    } else {
        Modifier
    }
    Row(
        modifier = semantics.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        StatValue(valueA, highlighted = better == ComparisonSide.A, bold = bold, modifier = Modifier.weight(1f))
        Text(
            text = label.orEmpty(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        StatValue(valueB, highlighted = better == ComparisonSide.B, bold = bold, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StatValue(text: String, highlighted: Boolean, bold: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
        color = if (highlighted) BlStatsTheme.extendedColors.positive else MaterialTheme.colorScheme.onSurface,
        fontWeight = if (highlighted || bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center,
    )
}

/**
 * Шапка окна: обложка слева, справа от неё название (переносится целиком, без многоточия) и значок сложности.
 * Обложка только украшает: название TalkBack читает текстом, нажатия у неё нет.
 */
@Composable
private fun MapHeader(map: MapComparison) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MapCover(
            coverUrl = map.map.coverUrl,
            mapName = map.map.name,
            modifier = Modifier.testTag(SheetCoverTag),
            size = CoverSize,
            decorative = true,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = map.map.name, style = MaterialTheme.typography.titleMedium)
            DifficultyBadge(difficulty = map.difficulty)
        }
    }
}

@StringRes
private fun MapStatRow.labelRes(): Int = when (this) {
    MapStatRow.Accuracy -> R.string.compare_stat_accuracy
    MapStatRow.Pp -> R.string.compare_stat_pp
    MapStatRow.Rank -> R.string.compare_stat_rank
    MapStatRow.Score -> R.string.compare_stat_score
    MapStatRow.MaxCombo -> R.string.compare_stat_max_combo
    MapStatRow.MissedNotes -> R.string.compare_stat_missed
    MapStatRow.BadCuts -> R.string.compare_stat_bad_cuts
    MapStatRow.BombsHit -> R.string.compare_stat_bombs
    MapStatRow.WallsHit -> R.string.compare_stat_walls
    MapStatRow.Pauses -> R.string.compare_stat_pauses
    MapStatRow.FullCombo -> R.string.compare_stat_full_combo
    MapStatRow.Modifiers -> R.string.compare_stat_modifiers
    MapStatRow.Date -> R.string.compare_stat_date
}

/**
 * Значение строки для игрока. Прочерк — если игрок карту не играл, если PP нет (нерейтинговый скор), если место
 * неизвестно или если нет модификаторов.
 */
@Composable
private fun MapStatRow.value(score: Score?): String {
    val none = stringResource(R.string.compare_no_value)
    return if (score == null) none else value(score, none)
}

@Composable
private fun MapStatRow.value(score: Score, none: String): String {
    val locale = currentLocale()
    val count = count(score)
    return count?.let { formatCount(it, locale) } ?: when (this) {
        MapStatRow.Accuracy -> formatAccuracy(score.accuracy, locale)
        MapStatRow.Pp -> if (score.pp > 0) {
            stringResource(DsR.string.ds_pp_value, formatDecimal(score.pp, locale))
        } else {
            none
        }
        MapStatRow.Rank -> if (score.rank > 0) {
            stringResource(R.string.compare_rank_value, formatCount(score.rank, locale))
        } else {
            none
        }
        MapStatRow.FullCombo -> stringResource(if (score.fullCombo) R.string.compare_yes else R.string.compare_no)
        MapStatRow.Modifiers -> score.modifiers.joinToString(", ").ifEmpty { none }
        MapStatRow.Date -> formatStatDate(score.postedAt, locale, ZoneId.systemDefault())
        else -> none
    }
}

/** Строки, значение которых целое число с разделителями тысяч; у остальных `null`. */
private fun MapStatRow.count(score: Score): Int? = when (this) {
    MapStatRow.Score -> score.modifiedScore
    MapStatRow.MaxCombo -> score.maxCombo
    MapStatRow.MissedNotes -> score.missedNotes
    MapStatRow.BadCuts -> score.badCuts
    MapStatRow.BombsHit -> score.bombCuts
    MapStatRow.WallsHit -> score.wallsHit
    MapStatRow.Pauses -> score.pauses
    else -> null
}
