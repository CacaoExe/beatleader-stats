package io.github.nahaichukplaton.blstats.feature.search

import androidx.lifecycle.SavedStateHandle

/**
 * Место в рейтинге лидерборда: какой рейтинг открыт, на какой странице и сколько в нём страниц.
 *
 * Лежит в [SavedStateHandle], поэтому переживает смерть процесса. Число страниц хранится вместе с номером: после
 * восстановления полоса страниц видна, даже если сама страница не загрузилась.
 */
internal class RankingPosition(private val savedState: SavedStateHandle) {
    /** Номер страницы, с 1. */
    val page: Int get() = savedState[KeyPage] ?: 1

    /** Сколько страниц в открытом рейтинге; `null`, пока сервер ни разу не ответил. */
    val pageCount: Int? get() = savedState[KeyPageCount]

    /** Открывает рейтинг страны [country] (`null` — мировой). Другой рейтинг начинается с первой страницы. */
    fun open(country: String?) {
        // Страна хранится и для мирового рейтинга (пустой строкой): null значит «ещё ничего не открывали».
        val ranking = country.orEmpty()
        if (savedState.get<String>(KeyRanking) == ranking) return
        savedState[KeyRanking] = ranking
        savedState[KeyPage] = 1
        savedState.remove<Int>(KeyPageCount)
    }

    fun goTo(page: Int) {
        savedState[KeyPage] = page
    }

    fun updatePageCount(pageCount: Int) {
        savedState[KeyPageCount] = pageCount
    }

    private companion object {
        const val KeyRanking = "rankingCountry"
        const val KeyPage = "rankingPage"
        const val KeyPageCount = "rankingPageCount"
    }
}
