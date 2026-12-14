package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.annotation.StringRes
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.feature.scores.R

@StringRes
internal fun ScoreSort.labelRes(): Int = when (this) {
    ScoreSort.Top -> R.string.scores_sort_pp
    ScoreSort.Recent -> R.string.scores_sort_date
    ScoreSort.Accuracy -> R.string.scores_sort_accuracy
    ScoreSort.Stars -> R.string.scores_sort_stars
    ScoreSort.Rank -> R.string.scores_sort_rank
    ScoreSort.Mistakes -> R.string.scores_sort_mistakes
    ScoreSort.Pauses -> R.string.scores_sort_pauses
}
