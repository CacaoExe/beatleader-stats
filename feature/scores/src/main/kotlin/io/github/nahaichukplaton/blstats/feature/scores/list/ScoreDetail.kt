package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.feature.scores.R
import io.github.nahaichukplaton.blstats.feature.scores.format.formatScoreDate
import java.time.Instant
import java.time.ZoneId

/** Значение сортировки, которого нет на карточке скора. */
internal sealed interface ScoreDetail {
    data class Date(val postedAt: Instant) : ScoreDetail

    data class Rank(val rank: Int) : ScoreDetail

    data class Pauses(val count: Int) : ScoreDetail
}

/** Деталь для карточки: у остальных сортировок их значение там уже видно. */
internal fun ScoreSort.detailOf(score: Score): ScoreDetail? = when (this) {
    ScoreSort.Recent -> ScoreDetail.Date(score.postedAt)
    ScoreSort.Rank -> ScoreDetail.Rank(score.rank)
    ScoreSort.Pauses -> ScoreDetail.Pauses(score.pauses)
    ScoreSort.Top, ScoreSort.Accuracy, ScoreSort.Stars, ScoreSort.Mistakes -> null
}

@Composable
internal fun ScoreDetail.text(): String = when (this) {
    is ScoreDetail.Date -> formatScoreDate(postedAt, currentLocale(), ZoneId.systemDefault())
    is ScoreDetail.Rank -> stringResource(
        R.string.scores_detail_rank,
        // Место 0 — неизвестное.
        if (rank > 0) rank else stringResource(R.string.score_rank_unknown),
    )
    is ScoreDetail.Pauses -> pausesText(count)
}

/** Число пауз текстом. Единица — отдельной строкой, чтобы не зависеть от правил множественного числа системы. */
@Composable
private fun pausesText(count: Int): String = if (count == 1) {
    stringResource(R.string.scores_detail_one_pause)
} else {
    pluralStringResource(R.plurals.scores_detail_pauses, count, count)
}
