package io.github.nahaichukplaton.blstats.feature.profile

import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.Player
import java.util.Locale

/** Главные числа профиля: PP и глобальный ранг, в таком порядке. */
internal fun heroMetrics(player: Player, locale: Locale): List<Metric> {
    val stats = player.stats
    return listOf(
        Metric(
            label = R.string.profile_metric_pp,
            value = formatDecimal(player.pp, locale),
            change = stats?.let { ProfileFormat.ppChange(player.pp, it.lastWeekPp, locale) },
        ),
        Metric(
            label = R.string.profile_metric_rank,
            value = ProfileFormat.playerRank(player.rank, locale),
            change = stats?.let { ProfileFormat.rankChange(player.rank, it.lastWeekRank, locale) },
        ),
    )
}

/** Остальные показатели: ранг в стране, затем строки статистики (их нет, пока нет `stats`). */
internal fun detailMetrics(player: Player, locale: Locale): List<Metric> {
    val stats = player.stats
    val countryRank = Metric(
        label = R.string.profile_metric_country_rank,
        value = ProfileFormat.playerRank(player.countryRank, locale),
        change = stats?.let { ProfileFormat.rankChange(player.countryRank, it.lastWeekCountryRank, locale) },
    )
    val statRows = stats?.let {
        listOf(
            Metric(R.string.profile_metric_accuracy, formatAccuracy(it.averageRankedAccuracy, locale)),
            Metric(R.string.profile_metric_top_pp, formatDecimal(it.topPp, locale)),
            Metric(R.string.profile_metric_plays, formatCount(it.totalPlayCount, locale)),
            Metric(R.string.profile_metric_ranked_plays, formatCount(it.rankedPlayCount, locale)),
        )
    }
    return listOf(countryRank) + statRows.orEmpty()
}
