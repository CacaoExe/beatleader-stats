package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.PagingSource
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.network.Page
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetworkPagingSourceTest {
    private val requests = mutableListOf<Pair<Int, Int>>()
    private var failure: DataError? = null

    private val source = NetworkPagingSource(pageSize = 2, key = { it }) { page, count ->
        requests += page to count
        failure?.let { return@NetworkPagingSource DataResult.Failure(it) }
        val all = (1..5).toList()
        DataResult.Success(Page(all.drop((page - 1) * count).take(count), page, count, all.size))
    }

    private suspend fun load(key: Int?) =
        source.load(PagingSource.LoadParams.Refresh(key = key, loadSize = 6, placeholdersEnabled = false))

    @Test
    fun `first load starts at page one and asks for the page size, not the load size`() = runTest {
        val result = load(key = null) as PagingSource.LoadResult.Page

        assertEquals(listOf(1, 2), result.data)
        assertEquals(listOf(1 to 2), requests)
        assertNull(result.prevKey)
        assertEquals(2, result.nextKey)
    }

    @Test
    fun `middle page links both ways`() = runTest {
        val result = load(key = 2) as PagingSource.LoadResult.Page

        assertEquals(listOf(3, 4), result.data)
        assertEquals(1, result.prevKey)
        assertEquals(3, result.nextKey)
    }

    @Test
    fun `last page has no next key`() = runTest {
        val result = load(key = 3) as PagingSource.LoadResult.Page

        assertEquals(listOf(5), result.data)
        assertNull(result.nextKey)
    }

    @Test
    fun `a failed page is a load error carrying the data error`() = runTest {
        failure = DataError.RateLimited()

        val result = load(key = null) as PagingSource.LoadResult.Error

        assertEquals(DataError.RateLimited(), (result.throwable as DataErrorException).error)
    }

    // Строки сдвинулись между запросами: последняя запись страницы 1 пришла ещё раз первой на странице 2.
    private val shiftedPages = mapOf(1 to listOf(1, 2), 2 to listOf(2, 3))

    private fun shiftedSource(pages: Map<Int, List<Int>>, total: Int) =
        NetworkPagingSource(pageSize = 2, key = { it }) { page, count ->
            requests += page to count
            DataResult.Success(Page(pages.getValue(page), page, count, total))
        }

    private suspend fun NetworkPagingSource<Int>.loadPage(key: Int?) =
        load(PagingSource.LoadParams.Refresh(key = key, loadSize = 6, placeholdersEnabled = false))
            as PagingSource.LoadResult.Page

    @Test
    fun `a row repeated on the next page is dropped and the order is kept`() = runTest {
        val shifted = shiftedSource(shiftedPages, total = 4)

        val first = shifted.loadPage(key = null)
        val second = shifted.loadPage(key = 2)

        assertEquals(listOf(1, 2, 3), first.data + second.data)
        assertEquals(listOf(3), second.data)
        assertEquals(1, second.prevKey)
        assertNull(second.nextKey)
    }

    @Test
    fun `a new source after a refresh serves the same rows again`() = runTest {
        shiftedSource(shiftedPages, total = 4).also { it.loadPage(key = null) }.loadPage(key = 2)

        val refreshed = shiftedSource(shiftedPages, total = 4).loadPage(key = null)

        assertEquals(listOf(1, 2), refreshed.data)
    }

    @Test
    fun `a page made only of repeats does not stop the list`() = runTest {
        val pages = mapOf(1 to listOf(1, 2), 2 to listOf(1, 2), 3 to listOf(3, 4))
        val pager = networkPager(pageSize = 2, key = { it }) { page, count ->
            requests += page to count
            DataResult.Success(Page(pages.getValue(page), page, count, total = 6))
        }

        val rows = pager.asSnapshot { scrollTo(index = 3) }

        assertEquals(listOf(1, 2, 3, 4), rows)
        assertEquals(listOf(1, 2, 3), requests.map { it.first })
    }
}
