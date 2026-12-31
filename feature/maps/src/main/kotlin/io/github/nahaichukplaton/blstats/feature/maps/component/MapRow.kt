package io.github.nahaichukplaton.blstats.feature.maps.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.labelRes
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Режим карты, который показывается первым; у остальных режимов своё имя. */
internal const val StandardMode = "Standard"

private const val BadgeFillAlpha = 0.2f
private const val TitleWidthFraction = 0.7f
private const val CreditsWidthFraction = 0.5f
private const val CaptionWidthFraction = 0.3f
private val CoverSize = 64.dp
private val PlaceMinWidth = 32.dp

/** С этого масштаба шрифта место стоит над названием: в своём столбце оно не оставило бы места тексту. */
private const val StackedPlaceFontScale = 1.5f

/** По значку этой сложности заглушка узнаёт его размер. */
private val TypicalDifficulty =
    MapDifficulty(difficulty = Difficulty.ExpertPlus, mode = StandardMode, stars = 10.0, ranked = true)

/**
 * Строка карты для всех списков раздела: обложка, название, автор и маппер, значки сложностей.
 *
 * @param place место в подборке («#1») перед обложкой; без него столбца нет.
 * @param caption строка под значками вроде «50 plays».
 */
@Composable
internal fun MapRow(
    map: BeatMap,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    place: Int? = null,
    caption: String? = null,
) {
    val placeStacked = LocalDensity.current.fontScale >= StackedPlaceFontScale
    BlStatsCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        MapRowLayout(
            place = place?.takeIf { !placeStacked }?.let { { Place(it) } },
            cover = {
                MapCover(coverUrl = map.info.coverUrl, mapName = map.info.name, size = CoverSize, decorative = true)
            },
        ) {
            if (place != null && placeStacked) Place(place)
            Text(
                text = map.info.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val credits = creditsText(map.info.author, map.info.mapper)
            if (credits.isNotEmpty()) {
                Text(
                    text = credits,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DifficultyBadges(map)
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * Заглушка [MapRow] той же высоты.
 *
 * @param hasPlace у строк списка есть место.
 * @param hasCaption у строк списка есть подпись под значками.
 */
@Composable
internal fun MapRowSkeleton(
    shimmer: Shimmer,
    modifier: Modifier = Modifier,
    hasPlace: Boolean = false,
    hasCaption: Boolean = false,
) {
    val placeStacked = LocalDensity.current.fontScale >= StackedPlaceFontScale
    val place: @Composable () -> Unit = { SizedPlaceholder(shimmer = shimmer, inset = 2.dp) { Place(1) } }
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        MapRowLayout(
            place = place.takeIf { hasPlace && !placeStacked },
            cover = { ShimmerBox(Modifier.size(CoverSize), shimmer) },
        ) {
            if (hasPlace && placeStacked) place()
            LineSkeleton(shimmer, MaterialTheme.typography.titleMedium, TitleWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.bodySmall, CreditsWidthFraction)
            SizedPlaceholder(shimmer = shimmer) { MapBadge(TypicalDifficulty) }
            if (hasCaption) LineSkeleton(shimmer, MaterialTheme.typography.labelMedium, CaptionWidthFraction)
        }
    }
}

/** «Автор · маппер»; если чего-то нет, остаётся одно имя без точки. */
@Composable
internal fun creditsText(author: String, mapper: String): String = when {
    author.isBlank() -> mapper
    mapper.isBlank() -> author
    else -> stringResource(DsR.string.ds_map_credits, author, mapper)
}

/** Сложности для строки: Standard, а если его нет — первого режима карты, чтобы названия не повторялись. */
internal fun BeatMap.rowDifficulties(): List<MapDifficulty> {
    val all = difficulties.map { it.difficulty }
    val mode = if (all.any { it.mode == StandardMode }) StandardMode else all.firstOrNull()?.mode
    return all.filter { it.mode == mode }
}

@Composable
private fun MapRowLayout(
    place: (@Composable () -> Unit)?,
    cover: @Composable () -> Unit,
    lines: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        place?.invoke()
        cover()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { lines() }
    }
}

@Composable
private fun Place(place: Int) {
    Text(
        text = stringResource(R.string.maps_place, formatCount(place, currentLocale())),
        modifier = Modifier.widthIn(min = PlaceMinWidth),
        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
        softWrap = false,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DifficultyBadges(map: BeatMap) {
    val difficulties = remember(map) { map.rowDifficulties() }
    if (difficulties.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        difficulties.forEach { MapBadge(it) }
    }
}

/**
 * Со звёздами — только их число в цвете сложности: до пяти значков встают в ряд. Без звёзд — название.
 *
 * @param nameSpoken читать в TalkBack и название сложности; `false`, если оно написано рядом.
 */
@Composable
internal fun MapBadge(difficulty: MapDifficulty, starsDigits: Int = 1, nameSpoken: Boolean = true) {
    val stars = difficulty.stars
    if (stars == null) {
        DifficultyBadge(difficulty = difficulty)
        return
    }
    val locale = currentLocale()
    val color = BlStatsTheme.extendedColors.difficulty(difficulty.difficulty)
    val shown = formatDecimal(stars, locale, fractionDigits = starsDigits)
    val spoken = if (nameSpoken) {
        stringResource(R.string.maps_badge_stars_spoken, stringResource(difficulty.difficulty.labelRes()), shown)
    } else {
        stringResource(R.string.map_stars_spoken, shown)
    }
    Text(
        text = stringResource(R.string.maps_badge_stars, shown),
        modifier = Modifier
            .semantics { contentDescription = spoken }
            // Как у DifficultyBadge: непрозрачная заливка, чтобы контраст не зависел от фона карточки.
            .background(color.copy(alpha = BadgeFillAlpha).compositeOver(Color.Black), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
        fontWeight = FontWeight.Medium,
        softWrap = false,
    )
}

/** Заглушка строки текста со стилем [style]. */
@Composable
internal fun LineSkeleton(shimmer: Shimmer, style: TextStyle, widthFraction: Float) {
    SizedPlaceholder(shimmer = shimmer, modifier = Modifier.fillMaxWidth(widthFraction), inset = 2.dp) {
        Text(text = " ", style = style)
    }
}

@Preview(widthDp = 393)
@Composable
private fun MapRowPreview() {
    BlStatsTheme {
        BlStatsBackground {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MapRow(map = PreviewMaps.ranked, onClick = {})
                MapRow(map = PreviewMaps.unranked, onClick = {}, place = 1, caption = "50 plays")
                MapRowSkeleton(rememberShimmer())
            }
        }
    }
}
