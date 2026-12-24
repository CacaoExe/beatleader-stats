package io.github.nahaichukplaton.blstats.feature.scores.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.feature.scores.R
import java.util.Locale

/** Место скора на карте без «#». Место 0 — неизвестное: вместо него тире. */
@Composable
internal fun rankNumber(rank: Int, locale: Locale): String =
    if (rank > 0) formatCount(rank, locale) else stringResource(R.string.score_rank_unknown)
