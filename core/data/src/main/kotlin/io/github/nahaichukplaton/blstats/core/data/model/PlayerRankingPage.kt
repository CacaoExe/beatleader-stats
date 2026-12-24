package io.github.nahaichukplaton.blstats.core.data.model

import io.github.nahaichukplaton.blstats.core.model.Player

/**
 * Одна страница рейтинга игроков по PP.
 *
 * @property players игроки страницы в порядке сервера; пусто, если страницы с таким номером нет.
 * @property total сколько игроков во всём рейтинге (мировом или страны), а не на странице.
 */
data class PlayerRankingPage(
    val players: List<Player>,
    val total: Int,
) {
    /** Сколько страниц в рейтинге; у пустого рейтинга одна (пустая) страница. */
    val pageCount: Int get() = ((total - 1) / PAGE_SIZE + 1).coerceAtLeast(1)

    companion object {
        /** Игроков на странице. */
        const val PAGE_SIZE = 50
    }
}
