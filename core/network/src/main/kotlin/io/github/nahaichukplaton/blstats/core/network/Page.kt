package io.github.nahaichukplaton.blstats.core.network

/**
 * Страница списка из API.
 *
 * @property page номер страницы, с 1.
 * @property total общее число элементов во всём списке.
 */
data class Page<T>(
    val items: List<T>,
    val page: Int,
    val itemsPerPage: Int,
    val total: Int,
) {
    /** Есть ли следующая страница. Пустая страница всегда последняя. */
    val hasMore: Boolean get() = items.isNotEmpty() && page * itemsPerPage < total
}
