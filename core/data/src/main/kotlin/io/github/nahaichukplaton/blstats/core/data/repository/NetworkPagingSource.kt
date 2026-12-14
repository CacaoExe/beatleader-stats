package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.network.Page
import kotlinx.coroutines.flow.Flow

/**
 * Постраничный список прямо из сети, без Room: ключ — номер страницы с 1.
 *
 * Страницу всегда просим размером [pageSize]: номера страниц в API привязаны к размеру,
 * поэтому первая загрузка тоже [pageSize] (см. [networkPager]). Ошибка страницы приходит как
 * `LoadResult.Error(DataErrorException)`: Paging 3 сообщает об ошибках только так.
 *
 * Список живой: пока его листают, строки сдвигаются, и последняя запись страницы N приходит ещё раз на странице N+1,
 * а повторный ключ роняет `LazyColumn`. Поэтому источник помнит выданные [key] и отбрасывает повторы.
 * Страница из одних повторов уходит пустой, но с `nextKey`: Paging сам догружает следующую. Новый источник
 * (обновление) начинает с пустого множества.
 */
internal class NetworkPagingSource<T : Any>(
    private val pageSize: Int,
    private val key: (T) -> Any,
    private val fetch: suspend (page: Int, count: Int) -> DataResult<Page<T>>,
) : PagingSource<Int, T>() {
    private val seen = mutableSetOf<Any>()

    // Обновление всегда начинается с первой страницы: списки живые, старое место в них не имеет смысла.
    override fun getRefreshKey(state: PagingState<Int, T>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val page = params.key ?: FIRST_PAGE
        return when (val result = fetch(page, pageSize)) {
            is DataResult.Success -> LoadResult.Page(
                data = result.data.items.filter { seen.add(key(it)) },
                prevKey = if (page > FIRST_PAGE) page - 1 else null,
                nextKey = if (result.data.hasMore) page + 1 else null,
            )
            is DataResult.Failure -> LoadResult.Error(DataErrorException(result.error))
        }
    }

    private companion object {
        const val FIRST_PAGE = 1
    }
}

/** `Pager` над [NetworkPagingSource] без RemoteMediator и без кэша. */
internal fun <T : Any> networkPager(
    pageSize: Int,
    key: (T) -> Any,
    fetch: suspend (page: Int, count: Int) -> DataResult<Page<T>>,
): Flow<PagingData<T>> = Pager(
    config = PagingConfig(pageSize = pageSize, initialLoadSize = pageSize, enablePlaceholders = false),
    pagingSourceFactory = { NetworkPagingSource(pageSize, key, fetch) },
).flow
