package io.github.nahaichukplaton.blstats.home

/** Имена игроков закреплённого сравнения для подписи кнопки. */
data class PinnedComparisonLabel(val nameA: String, val nameB: String)

/** Состояние экрана «Главная». */
data class HomeUiState(
    /** Имена закреплённой пары; `null`, если пара не закреплена или имя игрока ещё неизвестно. */
    val pinnedComparison: PinnedComparisonLabel? = null,
)
