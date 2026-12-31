package io.github.nahaichukplaton.blstats.feature.maps.playlists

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

internal fun <T : Any> loaded(items: List<T>): Flow<PagingData<T>> = MutableStateFlow(PagingData.from(items))

internal fun <T : Any> failed(error: DataError): Flow<PagingData<T>> =
    withRefresh(LoadState.Error(DataErrorException(error)))

internal fun <T : Any> loading(): Flow<PagingData<T>> = withRefresh(LoadState.Loading)

private fun <T : Any> withRefresh(refresh: LoadState): Flow<PagingData<T>> {
    val idle = LoadState.NotLoading(endOfPaginationReached = false)
    return MutableStateFlow(PagingData.from(emptyList(), LoadStates(refresh, prepend = idle, append = idle)))
}

/** Первая загрузка падает с [error], повтор отдаёт [items]. */
internal fun <T : Any> failedOnce(error: DataError, items: List<T>): Flow<PagingData<T>> {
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
