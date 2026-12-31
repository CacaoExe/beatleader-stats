package io.github.nahaichukplaton.blstats.feature.maps.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.labelRes
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.LineSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.component.MapBadge
import io.github.nahaichukplaton.blstats.feature.maps.component.SizedPlaceholder
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

private const val SkeletonWidthFraction = 0.6f
private val RowPadding = 14.dp

/** Во сколько раз плашка даты шире соседних: «Nov 10, 2025» стоит в одну строку и с боковыми отступами капсулы. */
private const val UploadedWeight = 1.7f

/** По этой дате заглушка узнаёт, сколько строк займёт настоящая. */
private val TypicalUpload = Instant.parse("2025-11-28T12:00:00Z")

/** Длина, BPM и дата загрузки. */
@Composable
internal fun MapFacts(map: BeatMap) {
    val locale = currentLocale()
    Facts(
        length = formatLength(map.info.duration),
        bpm = formatCount(map.info.bpm.roundToInt(), locale),
        uploaded = formatUploadDate(map.uploadedAt, locale, ZoneId.systemDefault()),
    )
}

/** Заглушка [MapFacts] того же размера. */
@Composable
internal fun MapFactsSkeleton(shimmer: Shimmer) {
    SizedPlaceholder(shimmer = shimmer) {
        Facts(
            length = "0:00",
            bpm = "000",
            uploaded = formatUploadDate(TypicalUpload, currentLocale(), ZoneId.systemDefault()),
        )
    }
}

@Composable
private fun Facts(length: String, bpm: String, uploaded: String) {
    val facts = listOf(
        stringResource(R.string.map_length) to length,
        stringResource(R.string.map_bpm) to bpm,
        stringResource(R.string.map_uploaded) to uploaded,
    )
    if (LocalDensity.current.fontScale >= StackedFontScale) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            facts.forEach { (label, value) -> Fact(label, value, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            facts.forEachIndexed { index, (label, value) ->
                val weight = if (index == facts.lastIndex) UploadedWeight else 1f
                Fact(label, value, Modifier.weight(weight).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier) {
    BlStatsCard(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Сложность карты: нажатие открывает её лидерборд. Не поместившееся число попыток переносится целиком.
 *
 * Звёзды стоят в значке: цвет сложности прямо на плашке не даёт контраста 4,5:1.
 *
 * @param showMode написать и режим: «Lawless · Expert+».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LeaderboardRow(item: BeatMapDifficulty, onClick: () -> Unit, showMode: Boolean = false) {
    val difficulty = item.difficulty
    val color = BlStatsTheme.extendedColors.difficulty(difficulty.difficulty)
    val name = stringResource(difficulty.difficulty.labelRes())
    BlStatsCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .padding(vertical = RowPadding)
                    .size(width = 4.dp, height = 24.dp)
                    .background(color, RoundedCornerShape(2.dp)),
            )
            FlowRow(
                modifier = Modifier.weight(1f).padding(vertical = RowPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showMode) {
                            stringResource(R.string.map_mode_difficulty, modeName(difficulty.mode), name)
                        } else {
                            name
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (difficulty.stars != null) {
                        // Название сложности уже прочитано слева.
                        MapBadge(difficulty, starsDigits = 2, nameSpoken = false)
                    }
                }
                Text(
                    text = attemptsText(item.attempts),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_maps_chevron),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun LeaderboardRowSkeleton(shimmer: Shimmer) {
    BlStatsCard(modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = RowPadding + 2.dp)) {
            LineSkeleton(shimmer, MaterialTheme.typography.titleSmall, SkeletonWidthFraction)
        }
    }
}

/** «1 attempt» / «855 attempts». Единица — отдельной строкой: форму plurals Android выбирает по языку системы. */
@Composable
private fun attemptsText(count: Int): String = if (count == 1) {
    stringResource(R.string.map_one_attempt)
} else {
    pluralStringResource(R.plurals.map_attempts, count, formatCount(count, currentLocale()))
}

/** Имя режима словами; режимы, которые добавляют моды, остаются как есть. */
@Composable
private fun modeName(mode: String): String = when (mode) {
    "OneSaber" -> stringResource(R.string.map_mode_one_saber)
    "NoArrows" -> stringResource(R.string.map_mode_no_arrows)
    "90Degree" -> stringResource(R.string.map_mode_90)
    "360Degree" -> stringResource(R.string.map_mode_360)
    else -> mode
}
