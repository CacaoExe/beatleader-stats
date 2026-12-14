package io.github.nahaichukplaton.blstats.core.database

import androidx.paging.PagingSource
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScoreListStoreTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var store: ScoreListStore

    private val player = "76561190000000001"

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        store = ScoreListStore(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun load(sort: ScoreSort, playerId: String = player, search: String? = null): List<Score> {
        val params = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 100, placeholdersEnabled = false)
        val result = store.pagingSource(playerId, sort, search).load(params)
        return (result as PagingSource.LoadResult.Page).data.map { it.toModel() }
    }

    @Test
    fun `list keeps the order in which the server returned the scores`() = runTest {
        // pp идёт не по убыванию: порядок задаёт сервер, а не сортировка по колонке.
        val scores = listOf(testScore(1, pp = 100.0), testScore(2, pp = 300.0), testScore(3, pp = 200.0))

        store.savePage(player, ScoreSort.Top, scores, firstPosition = 0, nextPage = 2, replace = true)

        assertEquals(scores, load(ScoreSort.Top))
    }

    @Test
    fun `a score saved on two pages is listed once`() = runTest {
        store.savePage(player, ScoreSort.Top, listOf(testScore(10), testScore(11)), 0, nextPage = 2, replace = true)

        store.savePage(player, ScoreSort.Top, listOf(testScore(11), testScore(12)), 2, nextPage = null, replace = false)

        assertEquals(listOf(10L, 11L, 12L), load(ScoreSort.Top).map { it.id })
    }

    @Test
    fun `next page is appended after the first one`() = runTest {
        val first = listOf(testScore(1), testScore(2))
        val second = listOf(testScore(3), testScore(4))
        store.savePage(player, ScoreSort.Top, first, firstPosition = 0, nextPage = 2, replace = true)

        store.savePage(player, ScoreSort.Top, second, firstPosition = 2, nextPage = null, replace = false)

        assertEquals(first + second, load(ScoreSort.Top))
    }

    @Test
    fun `replacing clears the old list but keeps other lists`() = runTest {
        store.savePage(player, ScoreSort.Top, listOf(testScore(1), testScore(2)), 0, nextPage = 2, replace = true)
        store.savePage(player, ScoreSort.Recent, listOf(testScore(2), testScore(3)), 0, nextPage = 2, replace = true)
        store.savePage("other", ScoreSort.Top, listOf(testScore(9, playerId = "other")), 0, null, replace = true)

        store.savePage(player, ScoreSort.Top, listOf(testScore(5)), firstPosition = 0, nextPage = null, replace = true)

        assertEquals(listOf(5L), load(ScoreSort.Top).map { it.id })
        assertEquals(listOf(2L, 3L), load(ScoreSort.Recent).map { it.id })
        assertEquals(listOf(9L), load(ScoreSort.Top, playerId = "other").map { it.id })
    }

    @Test
    fun `score removed from a list stays available by id`() = runTest {
        store.savePage(player, ScoreSort.Top, listOf(testScore(1)), 0, nextPage = null, replace = true)

        store.savePage(player, ScoreSort.Top, listOf(testScore(2)), 0, nextPage = null, replace = true)

        assertEquals(testScore(1), database.scoreDao().getScore(1)?.toModel())
    }

    @Test
    fun `saving a page again updates the score in place`() = runTest {
        store.savePage(player, ScoreSort.Top, listOf(testScore(1, pp = 100.0)), 0, nextPage = null, replace = true)

        store.savePage(player, ScoreSort.Top, listOf(testScore(1, pp = 150.0)), 0, nextPage = null, replace = true)

        assertEquals(listOf(150.0), load(ScoreSort.Top).map { it.pp })
    }

    @Test
    fun `next page is null before saving, then a number, then null on the last page`() = runTest {
        assertNull(store.getNextPage(player, ScoreSort.Top))

        store.savePage(player, ScoreSort.Top, listOf(testScore(1)), 0, nextPage = 2, replace = true)
        assertEquals(2, store.getNextPage(player, ScoreSort.Top))
        assertNull(store.getNextPage(player, ScoreSort.Recent))

        store.savePage(player, ScoreSort.Top, listOf(testScore(2)), 1, nextPage = null, replace = false)
        assertNull(store.getNextPage(player, ScoreSort.Top))
    }

    @Test
    fun `saveScores stores scores without touching lists`() = runTest {
        store.saveScores(listOf(testScore(7)))

        assertEquals(testScore(7), database.scoreDao().getScore(7)?.toModel())
        assertEquals(emptyList<Score>(), load(ScoreSort.Top))
        assertNull(database.scoreDao().getScore(8))
    }

    @Test
    fun `any score on a map difficulty is found regardless of the player`() = runTest {
        val score = testScore(1, playerId = "someone")
        store.saveScores(listOf(score))

        val difficulty = score.difficulty.difficulty.apiValue
        val found = database.scoreDao().getAnyScoreOnMap(score.map.hash, difficulty, "Standard")

        assertEquals(score, found?.toModel())
    }

    @Test
    fun `search results are kept apart from the plain list`() = runTest {
        store.savePage(player, ScoreSort.Top, listOf(testScore(1), testScore(2)), 0, nextPage = 2, replace = true)

        store.savePage(
            player,
            ScoreSort.Top,
            listOf(testScore(3)),
            0,
            nextPage = null,
            replace = true,
            search = "love",
        )

        assertEquals(listOf(1L, 2L), load(ScoreSort.Top).map { it.id })
        assertEquals(listOf(3L), load(ScoreSort.Top, search = "love").map { it.id })
        assertEquals(2, store.getNextPage(player, ScoreSort.Top))
        assertNull(store.getNextPage(player, ScoreSort.Top, "love"))
    }

    @Test
    fun `a new search drops the previous search of the player but keeps plain lists`() = runTest {
        store.savePage(player, ScoreSort.Top, listOf(testScore(1)), 0, nextPage = null, replace = true)
        store.savePage(player, ScoreSort.Top, listOf(testScore(2)), 0, null, replace = true, search = "love")
        store.savePage("other", ScoreSort.Top, listOf(testScore(8, playerId = "other")), 0, null, true, "love")

        store.savePage(player, ScoreSort.Top, listOf(testScore(3)), 0, null, replace = true, search = "camellia")

        assertEquals(emptyList<Score>(), load(ScoreSort.Top, search = "love"))
        assertEquals(listOf(3L), load(ScoreSort.Top, search = "camellia").map { it.id })
        assertEquals(listOf(1L), load(ScoreSort.Top).map { it.id })
        assertEquals(listOf(8L), load(ScoreSort.Top, playerId = "other", search = "love").map { it.id })
    }

    @Test
    fun `search list ignores letter case`() = runTest {
        store.savePage(
            player,
            ScoreSort.Top,
            listOf(testScore(1)),
            0,
            nextPage = null,
            replace = true,
            search = "Love",
        )

        assertEquals(listOf(1L), load(ScoreSort.Top, search = "love").map { it.id })
        assertNull(store.getNextPage(player, ScoreSort.Top, "LOVE"))
    }
}
