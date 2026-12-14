package io.github.nahaichukplaton.blstats.core.data.repository

import android.database.sqlite.SQLiteException
import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.RemoteMediator.MediatorResult
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.ScoreListStore
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.network.Page
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalPagingApi::class)
@RunWith(RobolectricTestRunner::class)
class ScoreRemoteMediatorTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var store: ScoreListStore
    private lateinit var network: FakeBeatLeaderDataSource

    private val pageSize = 2
    private val emptyState = PagingState<Int, ScoreWithMap>(
        pages = emptyList(),
        anchorPosition = null,
        config = PagingConfig(pageSize),
        leadingPlaceholderCount = 0,
    )

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        store = ScoreListStore(database)
        network = FakeBeatLeaderDataSource()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun mediator(sort: ScoreSort = ScoreSort.Top, search: String? = null) =
        ScoreRemoteMediator(TEST_PLAYER_ID, sort, search, network, store, pageSize)

    private fun page(number: Int, total: Int, vararg ids: Long): DataResult<Page<Score>> =
        DataResult.Success(Page(ids.map { testScore(it) }, page = number, itemsPerPage = pageSize, total = total))

    private suspend fun cachedIds(sort: ScoreSort = ScoreSort.Top, search: String? = null): List<Long> {
        val params = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 100, placeholdersEnabled = false)
        val result = store.pagingSource(TEST_PLAYER_ID, sort, search).load(params)
        return (result as PagingSource.LoadResult.Page).data.map { it.score.id }
    }

    private fun MediatorResult.endReached(): Boolean = (this as MediatorResult.Success).endOfPaginationReached

    @Test
    fun `refresh loads the first page and caches it`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 5, 10, 11)

        val result = mediator().load(LoadType.REFRESH, emptyState)

        assertFalse(result.endReached())
        val expectedRequest = ScoresRequest(TEST_PLAYER_ID, ScoreSort.Top, page = 1, count = pageSize)
        assertEquals(listOf(expectedRequest), network.scoresRequests)
        assertEquals(listOf(10L, 11L), cachedIds())
    }

    @Test
    fun `append loads following pages until the list ends`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 5, 10, 11)
        network.scorePages[ScoreSort.Top to 2] = page(2, total = 5, 12, 13)
        network.scorePages[ScoreSort.Top to 3] = page(3, total = 5, 14)
        val mediator = mediator()
        mediator.load(LoadType.REFRESH, emptyState)

        val second = mediator.load(LoadType.APPEND, emptyState)
        val third = mediator.load(LoadType.APPEND, emptyState)
        val afterEnd = mediator.load(LoadType.APPEND, emptyState)

        assertFalse(second.endReached())
        assertTrue(third.endReached())
        assertTrue(afterEnd.endReached())
        assertEquals(listOf(1, 2, 3), network.scoresRequests.map { it.page })
        assertEquals(listOf(10L, 11L, 12L, 13L, 14L), cachedIds())
    }

    @Test
    fun `single short page ends the list at once`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 1, 10)

        assertTrue(mediator().load(LoadType.REFRESH, emptyState).endReached())
    }

    @Test
    fun `refresh replaces the cached list`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 4, 10, 11)
        network.scorePages[ScoreSort.Top to 2] = page(2, total = 4, 12, 13)
        val mediator = mediator()
        mediator.load(LoadType.REFRESH, emptyState)
        mediator.load(LoadType.APPEND, emptyState)
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 4, 20, 10)

        mediator.load(LoadType.REFRESH, emptyState)

        assertEquals(listOf(20L, 10L), cachedIds())
        // После обновления догрузка снова начинается со второй страницы.
        mediator.load(LoadType.APPEND, emptyState)
        assertEquals(listOf(1, 2, 1, 2), network.scoresRequests.map { it.page })
    }

    @Test
    fun `lists with different sorting do not affect each other`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 2, 10, 11)
        network.scorePages[ScoreSort.Recent to 1] = page(1, total = 2, 11, 30)

        mediator(ScoreSort.Top).load(LoadType.REFRESH, emptyState)
        mediator(ScoreSort.Recent).load(LoadType.REFRESH, emptyState)

        assertEquals(listOf(10L, 11L), cachedIds(ScoreSort.Top))
        assertEquals(listOf(11L, 30L), cachedIds(ScoreSort.Recent))
    }

    @Test
    fun `search goes to the network and into its own list`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 2, 10, 11)
        network.searchPages[Triple(ScoreSort.Top, "love", 1)] = page(1, total = 2, 40, 41)
        mediator().load(LoadType.REFRESH, emptyState)

        mediator(search = "love").load(LoadType.REFRESH, emptyState)

        val searchRequest = ScoresRequest(TEST_PLAYER_ID, ScoreSort.Top, page = 1, count = pageSize, search = "love")
        assertEquals(searchRequest, network.scoresRequests.last())
        assertEquals(listOf(40L, 41L), cachedIds(search = "love"))
        assertEquals(listOf(10L, 11L), cachedIds())
    }

    @Test
    fun `prepend and append before the first load make no requests`() = runTest {
        assertTrue(mediator().load(LoadType.PREPEND, emptyState).endReached())
        assertTrue(mediator().load(LoadType.APPEND, emptyState).endReached())

        assertEquals(emptyList<ScoresRequest>(), network.scoresRequests)
    }

    @Test
    fun `network error is reported and the cache stays`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 2, 10, 11)
        val mediator = mediator()
        mediator.load(LoadType.REFRESH, emptyState)
        network.scorePages[ScoreSort.Top to 1] = DataResult.Failure(DataError.Network)

        val result = mediator.load(LoadType.REFRESH, emptyState)

        val error = (result as MediatorResult.Error).throwable as DataErrorException
        assertEquals(DataError.Network, error.error)
        assertEquals(listOf(10L, 11L), cachedIds())
    }

    private fun MediatorResult.storageError(): DataError {
        val error = (this as MediatorResult.Error).throwable as DataErrorException
        assertTrue(error.cause is SQLiteException)
        return error.error
    }

    @Test
    fun `a storage failure while saving a page is an error the screen can show`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 5, 10, 11)
        database.failWritesTo("score_list_keys")

        val result = mediator().load(LoadType.REFRESH, emptyState)

        assertTrue(result.storageError() is DataError.Unknown)
    }

    @Test
    fun `a storage failure while reading the next page is an error the screen can show`() = runTest {
        network.scorePages[ScoreSort.Top to 1] = page(1, total = 5, 10, 11)
        val mediator = mediator()
        mediator.load(LoadType.REFRESH, emptyState)
        database.openHelper.writableDatabase.execSQL("DROP TABLE score_list_keys")

        val result = mediator.load(LoadType.APPEND, emptyState)

        assertTrue(result.storageError() is DataError.Unknown)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `cancelling a load is not turned into an error`() = runTest {
        network.scoresGate = CompletableDeferred()
        var result: MediatorResult? = null
        val job = launch { result = mediator().load(LoadType.REFRESH, emptyState) }
        runCurrent()

        job.cancelAndJoin()

        assertNull(result)
    }
}
