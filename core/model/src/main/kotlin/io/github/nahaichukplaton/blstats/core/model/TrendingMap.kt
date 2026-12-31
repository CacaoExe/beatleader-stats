package io.github.nahaichukplaton.blstats.core.model

/**
 * Карта в подборке [TrendingKind]. Какое из чисел есть, зависит от подборки, в [TrendingKind.TopVoted] нет ни одного.
 *
 * @property plays сколько раз в карту играли, сумма по всем сложностям, вместе с необычными режимами. Есть
 * в [TrendingKind.Today] и [TrendingKind.Week] (игры за период подборки) и в [TrendingKind.NewPopular], в остальных
 * `null`.
 * @property upvotes голоса «за» на BeatSaver. Есть только в [TrendingKind.BeatSaver], в остальных `null`.
 */
data class TrendingMap(
    val map: BeatMap,
    val plays: Int?,
    val upvotes: Int?,
)
