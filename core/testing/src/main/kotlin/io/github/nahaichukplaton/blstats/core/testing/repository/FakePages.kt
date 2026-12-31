package io.github.nahaichukplaton.blstats.core.testing.repository

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.model.DataError

private val Idle = LoadState.NotLoading(endOfPaginationReached = true)

/**
 * Весь список одной страницей или, если задана [error], пустой список с ошибкой загрузки, как у настоящего `Pager`.
 * Состояния загрузки заданы явно: без них `asSnapshot` ждёт завершения загрузки и не возвращается.
 */
internal fun <T : Any> pageOf(items: List<T>, error: DataError?): PagingData<T> = if (error == null) {
    PagingData.from(items, sourceLoadStates = LoadStates(Idle, Idle, Idle))
} else {
    PagingData.from(
        emptyList(),
        sourceLoadStates = LoadStates(refresh = LoadState.Error(DataErrorException(error)), Idle, Idle),
    )
}
