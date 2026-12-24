package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.feature.scores.R
import io.github.nahaichukplaton.blstats.feature.scores.format.rankNumber
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val AverageCutDigits = 1

/**
 * Одна плитка экрана деталей.
 *
 * @property note строка под значением, например «FC».
 */
internal data class TileData(
    val label: String,
    val value: String,
    val note: String? = null,
)

/** Главное число скора: точность и PP (только у рейтинговых). */
@Composable
internal fun heroTiles(score: Score, locale: Locale): List<TileData> = buildList {
    add(TileData(stringResource(R.string.score_accuracy), formatAccuracy(score.accuracy, locale)))
    if (score.pp > 0) {
        add(
            TileData(
                label = stringResource(R.string.score_pp),
                value = stringResource(DsR.string.ds_pp_value, formatDecimal(score.pp, locale)),
            ),
        )
    }
}

/** Короткие показатели под главным числом: место на карте, очки, максимальное комбо. */
@Composable
internal fun summaryTiles(score: Score, locale: Locale): List<TileData> = buildList {
    add(
        TileData(
            label = stringResource(R.string.score_rank),
            value = stringResource(R.string.score_rank_value, rankNumber(score.rank, locale)),
        ),
    )
    add(TileData(stringResource(R.string.score_points), formatCount(score.modifiedScore, locale)))
    add(
        TileData(
            label = stringResource(R.string.score_max_combo),
            value = formatCount(score.maxCombo, locale),
            note = if (score.fullCombo) stringResource(DsR.string.ds_full_combo) else null,
        ),
    )
}

/**
 * Один показатель строки ошибок: подпись, число и признак «не ноль».
 *
 * @property highlighted число отличается от нуля и выделяется цветом.
 */
internal data class MistakeSegment(val label: String, val value: String, val highlighted: Boolean)

/** Собирает сегменты строки ошибок: порядок сохраняется, ненулевые числа помечаются. */
internal fun mistakeSegments(items: List<Pair<String, Int>>, locale: Locale): List<MistakeSegment> =
    items.map { (label, count) -> MistakeSegment(label, formatCount(count, locale), highlighted = count != 0) }

/** Ошибки и паузы одной строкой показателей. */
@Composable
internal fun mistakeSegments(score: Score, locale: Locale): List<MistakeSegment> = mistakeSegments(
    items = listOf(
        stringResource(R.string.score_misses) to score.missedNotes,
        stringResource(R.string.score_bad_cuts) to score.badCuts,
        stringResource(R.string.score_bomb_cuts) to score.bombCuts,
        stringResource(R.string.score_walls_hit) to score.wallsHit,
        stringResource(R.string.score_pauses) to score.pauses,
    ),
    locale = locale,
)

/**
 * Что показывает карточка «Подробности»: точность при FC и/или блок рук.
 *
 * Модель не отличает «нет данных» от нуля (поля не null), поэтому ноль и не-число считаем отсутствием.
 */
internal data class DetailsCardParts(val fcAccuracy: Boolean, val hands: Boolean) {
    val isNotEmpty: Boolean get() = fcAccuracy || hands
}

internal fun detailsCardParts(stats: ScoreStats): DetailsCardParts = DetailsCardParts(
    fcAccuracy = stats.fcAccuracy.isFinite() && stats.fcAccuracy > 0.0,
    hands = listOf(stats.left.averageCut, stats.right.averageCut).any { it.isFinite() && it > 0.0 },
)

/** Точность при фулл-комбо, готовая к показу. */
@Composable
internal fun fcAccuracyData(stats: ScoreStats, locale: Locale): TileData =
    TileData(stringResource(R.string.score_fc_accuracy), formatAccuracy(stats.fcAccuracy, locale))

/** Средние очки за разрез (0–115) левой и правой руки. */
@Composable
internal fun handsData(stats: ScoreStats, locale: Locale): HandsData = HandsData(
    left = formatDecimal(stats.left.averageCut, locale, AverageCutDigits),
    right = formatDecimal(stats.right.averageCut, locale, AverageCutDigits),
)

internal data class HandsData(val left: String, val right: String)
