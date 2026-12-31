package io.github.nahaichukplaton.blstats.feature.maps

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.model.DataError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** @param endReached `false`, если ниже есть незагруженные строки. */
internal fun <T : Any> loadedPages(items: List<T>, endReached: Boolean = true): Flow<PagingData<T>> =
    pageWith(items, refresh = LoadState.NotLoading(endOfPaginationReached = false), endReached = endReached)

internal fun <T : Any> failedPages(error: DataError): Flow<PagingData<T>> =
    pageWith(emptyList(), LoadState.Error(DataErrorException(error)))

internal fun <T : Any> loadingPages(): Flow<PagingData<T>> = pageWith(emptyList(), LoadState.Loading)

private fun <T : Any> pageWith(
    items: List<T>,
    refresh: LoadState,
    endReached: Boolean = false,
): Flow<PagingData<T>> {
    val prepend = LoadState.NotLoading(endOfPaginationReached = true)
    val append = LoadState.NotLoading(endOfPaginationReached = endReached)
    return MutableStateFlow(PagingData.from(items, LoadStates(refresh, prepend, append)))
}

/** Первая загрузка падает с [error], повтор отдаёт [items]. */
internal fun <T : Any> failedOncePages(error: DataError, items: List<T>): Flow<PagingData<T>> {
    var failed = false
    val source = object : PagingSource<Int, T>() {
        override fun getRefreshKey(state: PagingState<Int, T>): Int? = null

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
            if (failed) return LoadResult.Page(items, prevKey = null, nextKey = null)
            failed = true
            return LoadResult.Error(DataErrorException(error))
        }
    }
    return Pager(PagingConfig(pageSize = 10, enablePlaceholders = false)) { source }.flow
}
