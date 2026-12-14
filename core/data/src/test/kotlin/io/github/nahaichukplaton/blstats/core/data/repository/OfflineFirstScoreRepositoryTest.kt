package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.LoadState
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.database.ScoreListStore
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.network.Page
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
class OfflineFirstScoreRepositoryTest {
    private lateinit var database: BlStatsDatabase
    private lateinit var store: ScoreListStore
    private lateinit var network: FakeBeatLeaderDataSource
    private lateinit var scoreStats: FakeScoreStatsDataSource
    private lateinit var clock: MutableClock
    private lateinit var repository: ScoreRepository
    private val log = RecordingDataLog()

    private val otherPlayer = "76561190000000002"
    private val map = testMap()
    private val key = LeaderboardKey(map.hash.uppercase(), Difficulty.ExpertPlus, "Standard")

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        store = ScoreListStore(database)
        network = FakeBeatLeaderDataSource()
        scoreStats = FakeScoreStatsDataSource()
        clock = MutableClock()
        repository = OfflineFirstScoreRepository(
            network,
            scoreStats,
            store,
            database.scoreDao(),
            database.mapDao(),
            CacheStampStore(database.cacheDao(), clock),
            log,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    // region Список

    /** Собирает список скоров так же, как это делает экран, и отдаёт то, что он показывает. */
    private fun TestScope.presentScores(sort: ScoreSort, search: String? = null): PagingDataPresenter<Score> {
        val presenter = object : PagingDataPresenter<Score>(mainContext = StandardTestDispatcher(testScheduler)) {
            override suspend fun presentPagingDataEvent(event: PagingDataEvent<Score>) = Unit
        }
        backgroundScope.launch {
            repository.observeScores(TEST_PLAYER_ID, sort, search).collectLatest { presenter.collectFrom(it) }
        }
        return presenter
    }

    /**
     * Запускает список и держит ответ сети, пока PagingSource не прочитал пустую базу.
     *
     * Без этого запись медиатора может пройти, пока Room ещё подключает слежение за таблицами при первом
     * чтении: пустой список тогда не получает уведомления об изменении и остаётся пустым. Нулевая задержка
     * фиктивной сети делает такой порядок возможным; в приложении гонка практически не встречается: окно
     * занимает миллисекунды, а сеть отвечает за сотни.
     */
    private suspend fun TestScope.presentScoresAfterEmptyRead(
        sort: ScoreSort,
        search: String? = null,
    ): PagingDataPresenter<Score> {
        val gate = CompletableDeferred<Unit>()
        network.scoresGate = gate
        val presenter = presentScores(sort, search)
        presenter.loadStateFlow.filterNotNull().first {
            it.mediator?.refresh is LoadState.Loading && it.source.refresh is LoadState.NotLoading
        }
        gate.complete(Unit)
        return presenter
    }

    @Test
    fun `scores are loaded from the network into the database and paged in server order`() = runTest {
        val scores = listOf(testScore(1, pp = 100.0), testScore(2, pp = 300.0), testScore(3, pp = 200.0))
        network.scorePages[ScoreSort.Top to 1] =
            DataResult.Success(Page(scores, page = 1, itemsPerPage = 50, total = 3))

        val presenter = presentScoresAfterEmptyRead(ScoreSort.Top)
        // asSnapshot здесь не годится: Room пишет и оповещает на своих потоках, и на медленной машине снимок
        // успевал сняться с ещё пустой базы. Поэтому ждём, пока в списке появятся строки.
        val shown = MutableStateFlow(presenter.snapshot().items)
        presenter.addOnPagesUpdatedListener { shown.value = presenter.snapshot().items }

        assertEquals(scores, shown.first { it.isNotEmpty() })
        val firstRequest = ScoresRequest(TEST_PLAYER_ID, ScoreSort.Top, page = 1, count = 50)
        assertEquals(firstRequest, network.scoresRequests.first())
        assertEquals(scores[0], database.scoreDao().getScore(1)?.toModel())
    }

    @Test
    fun `cached scores are shown when the network fails`() = runTest {
        val cached = listOf(testScore(1), testScore(2))
        store.savePage(TEST_PLAYER_ID, ScoreSort.Recent, cached, firstPosition = 0, nextPage = 2, replace = true)
        network.scorePages[ScoreSort.Recent to 1] = DataResult.Failure(DataError.Network)

        // asSnapshot возвращает снимок в момент ошибки, не дожидаясь чтения кэша, поэтому собираем список сами:
        // ждём, пока сеть ответит ошибкой, а чтение из базы завершится.
        val presenter = presentScores(ScoreSort.Recent)

        val states = presenter.loadStateFlow.filterNotNull().first {
            it.mediator?.refresh is LoadState.Error && it.source.refresh is LoadState.NotLoading
        }

        assertEquals(cached, presenter.snapshot().items)
        val error = (states.mediator?.refresh as LoadState.Error).error as DataErrorException
        assertEquals(DataError.Network, error.error)
    }

    @Test
    fun `search never shows scores of another query`() = runTest {
        val a = testScore(1)
        val b = testScore(2, map = testMap("2".repeat(40)))
        store.savePage(TEST_PLAYER_ID, ScoreSort.Top, listOf(a), 0, nextPage = null, replace = true, search = "love")
        network.searchPages[Triple(ScoreSort.Top, "camellia", 1)] =
            DataResult.Success(Page(listOf(b), page = 1, itemsPerPage = 50, total = 1))

        val first = presentScoresAfterEmptyRead(ScoreSort.Top, "camellia")
        val shown = MutableStateFlow(first.snapshot().items)
        first.addOnPagesUpdatedListener { shown.value = first.snapshot().items }
        assertEquals(listOf(b), shown.first { it.isNotEmpty() })

        // Второй прогон: сети нет, но кэш «camellia» остаётся, а скор A из «love» не появляется.
        network.searchPages[Triple(ScoreSort.Top, "camellia", 1)] = DataResult.Failure(DataError.Network)
        val second = presentScores(ScoreSort.Top, "camellia")
        second.loadStateFlow.filterNotNull().first {
            it.mediator?.refresh is LoadState.Error && it.source.refresh is LoadState.NotLoading
        }
        assertTrue(second.snapshot().items.none { it.id == a.id })
    }

    // endregion

    // region Скор по ID и скорстаты

    @Test
    fun `cached score is returned without a network request`() = runTest {
        val score = testScore(5)
        store.saveScores(listOf(score))

        assertEquals(DataResult.Success(score), repository.getScore(5))
        assertEquals(emptyList<Long>(), network.scoreByIdRequests)
    }

    @Test
    fun `score missing from the cache comes from the network and is not cached`() = runTest {
        val score = testScore(5, map = map.copy(bpm = 0.0))
        network.scoresById[5] = DataResult.Success(score)

        assertEquals(DataResult.Success(score), repository.getScore(5))
        assertEquals(listOf(5L), network.scoreByIdRequests)
        assertNull(database.scoreDao().getScore(5))
    }

    @Test
    fun `unknown score id is NotFound`() = runTest {
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getScore(404))
    }

    @Test
    fun `score stats come from the network`() = runTest {
        scoreStats.stats[5] = DataResult.Success(testScoreStats())

        assertEquals(DataResult.Success(testScoreStats()), repository.getScoreStats(5))
        assertEquals(DataResult.Failure(DataError.NotFound), repository.getScoreStats(6))
    }

    // endregion

    // region Последний скор

    @Test
    fun `the latest score is the newest cached one of that player`() = runTest {
        store.saveScores(listOf(testScore(1), testScore(3), testScore(2), testScore(9, playerId = otherPlayer)))

        assertEquals(3L, repository.getLatestScore(TEST_PLAYER_ID)?.id)
        assertEquals(9L, repository.getLatestScore(otherPlayer)?.id)
        assertNull(repository.getLatestScore("nobody"))
    }

    @Test
    fun `refreshing the latest score asks for one recent score and caches it`() = runTest {
        network.scorePages[ScoreSort.Recent to 1] = DataResult.Success(Page(listOf(testScore(7)), 1, 1, total = 1))

        assertEquals(DataResult.Success(Unit), repository.refreshLatestScore(TEST_PLAYER_ID))

        val request = ScoresRequest(TEST_PLAYER_ID, ScoreSort.Recent, page = 1, count = 1)
        assertEquals(listOf(request), network.scoresRequests)
        assertEquals(7L, repository.getLatestScore(TEST_PLAYER_ID)?.id)
    }

    @Test
    fun `a failed refresh of the latest score keeps the cache`() = runTest {
        store.saveScores(listOf(testScore(1)))
        network.scorePages[ScoreSort.Recent to 1] = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Failure(DataError.Network), repository.refreshLatestScore(TEST_PLAYER_ID))
        assertEquals(1L, repository.getLatestScore(TEST_PLAYER_ID)?.id)
    }

    // endregion

    // region Скор на карте

    @Test
    fun `score on map is requested with the cached map and difficulty and then cached`() = runTest {
        // Карта и сложность известны из скора другого игрока.
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        val fresh = testScore(2, map = map, pp = 310.0)
        network.scoreOnMap = DataResult.Success(fresh)

        val result = repository.getScoreOnMap(TEST_PLAYER_ID, key)

        assertEquals(DataResult.Success(fresh), result)
        assertEquals(listOf(ScoreOnMapRequest(TEST_PLAYER_ID, map, testDifficulty)), network.scoreOnMapRequests)
        assertEquals(fresh, database.scoreDao().getScore(2)?.toModel())
    }

    @Test
    fun `map not played by the player is a success with null`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        network.scoreOnMap = DataResult.Success(null)

        assertEquals(DataResult.Success(null), repository.getScoreOnMap(TEST_PLAYER_ID, key))
    }

    @Test
    fun `cached score on map is returned when the network fails`() = runTest {
        val cached = testScore(2, map = map)
        store.saveScores(listOf(cached))
        network.scoreOnMap = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Success(cached), repository.getScoreOnMap(TEST_PLAYER_ID, key))
    }

    @Test
    fun `network error is returned when the score on map is not cached`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        network.scoreOnMap = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Failure(DataError.Network), repository.getScoreOnMap(TEST_PLAYER_ID, key))
    }

    @Test
    fun `difficulty without cached scores is requested as unranked without stars`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        val expertKey = LeaderboardKey(map.hash, Difficulty.Expert, "Standard")

        repository.getScoreOnMap(TEST_PLAYER_ID, expertKey)

        val expected = MapDifficulty(Difficulty.Expert, mode = "Standard", stars = null, ranked = false)
        assertEquals(expected, network.scoreOnMapRequests.single().difficulty)
    }

    @Test
    fun `score on a map that is not cached fails without a network request`() = runTest {
        val result = repository.getScoreOnMap(TEST_PLAYER_ID, key)

        assertTrue(result is DataResult.Failure && result.error is DataError.Unknown)
        assertEquals(emptyList<ScoreOnMapRequest>(), network.scoreOnMapRequests)
    }

    // endregion

    // region Свежесть кэша

    @Test
    fun `fresh score on map is not requested again`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        val fresh = testScore(2, map = map, pp = 310.0)
        network.scoreOnMap = DataResult.Success(fresh)
        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        clock.advance(9.minutes)
        val again = repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        assertEquals(DataResult.Success(fresh), again)
        assertEquals(1, network.scoreOnMapRequests.size)
    }

    @Test
    fun `not played answer is cached for ten minutes`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        network.scoreOnMap = DataResult.Success(null)
        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        clock.advance(9.minutes)
        assertEquals(DataResult.Success(null), repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false))
        assertEquals(1, network.scoreOnMapRequests.size)

        clock.advance(1.minutes)
        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)
        assertEquals(2, network.scoreOnMapRequests.size)
    }

    @Test
    fun `forced score on map ignores freshness`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        network.scoreOnMap = DataResult.Success(null)
        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        repository.getScoreOnMap(TEST_PLAYER_ID, key)

        assertEquals(2, network.scoreOnMapRequests.size)
    }

    @Test
    fun `failed score on map request is not remembered as not played`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        network.scoreOnMap = DataResult.Failure(DataError.Network)
        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        assertEquals(2, network.scoreOnMapRequests.size)
        assertEquals(CachedScoreOnMap.Unknown, repository.getCachedScoreOnMap(TEST_PLAYER_ID, key))
    }

    @Test
    fun `not played answer is shared by keys that differ only in hash case`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        network.scoreOnMap = DataResult.Success(null)
        repository.getScoreOnMap(TEST_PLAYER_ID, key, force = false)

        val lower = LeaderboardKey(map.hash.lowercase(), Difficulty.ExpertPlus, "Standard")
        assertEquals(DataResult.Success(null), repository.getScoreOnMap(TEST_PLAYER_ID, lower, force = false))

        assertEquals(1, network.scoreOnMapRequests.size)
        assertEquals(CachedScoreOnMap.NotPlayed, repository.getCachedScoreOnMap(TEST_PLAYER_ID, key))
    }

    @Test
    fun `cached score on map knows played, not played and unknown`() = runTest {
        val played = testScore(2, map = map)
        store.saveScores(listOf(played))
        val unplayed = LeaderboardKey(map.hash, Difficulty.Expert, "Standard")

        assertEquals(CachedScoreOnMap.Played(played), repository.getCachedScoreOnMap(TEST_PLAYER_ID, key))
        assertEquals(CachedScoreOnMap.Unknown, repository.getCachedScoreOnMap(TEST_PLAYER_ID, unplayed))
        assertEquals(CachedScoreOnMap.Unknown, repository.getCachedScoreOnMap(otherPlayer, key))
    }

    @Test
    fun `fresh top scores are not requested again unless forced`() = runTest {
        val scores = listOf(testScore(1, pp = 300.0), testScore(2, map = testMap("2".repeat(40)), pp = 200.0))
        network.scoresByPlayer[TEST_PLAYER_ID] = DataResult.Success(Page(scores, 1, 50, 2))
        repository.getTopScores(TEST_PLAYER_ID, count = 50, force = false)

        clock.advance(9.minutes)
        val again = repository.getTopScores(TEST_PLAYER_ID, count = 50, force = false)

        assertEquals(DataResult.Success(scores), again)
        assertEquals(1, network.scoresRequests.size)

        repository.getTopScores(TEST_PLAYER_ID, count = 50)
        assertEquals(2, network.scoresRequests.size)
    }

    @Test
    fun `stale top scores are requested again`() = runTest {
        network.scoresByPlayer[TEST_PLAYER_ID] = DataResult.Success(Page(listOf(testScore(1)), 1, 50, 1))
        repository.getTopScores(TEST_PLAYER_ID, count = 50, force = false)

        clock.advance(11.minutes)
        repository.getTopScores(TEST_PLAYER_ID, count = 50, force = false)

        assertEquals(2, network.scoresRequests.size)
    }

    @Test
    fun `cached top scores are null until loaded and then keep the server order`() = runTest {
        val first = testScore(1, pp = 100.0)
        val second = testScore(2, map = testMap("2".repeat(40)), pp = 300.0)
        assertNull(repository.getCachedTopScores(TEST_PLAYER_ID, 50))
        network.scoresByPlayer[TEST_PLAYER_ID] = DataResult.Success(Page(listOf(second, first), 1, 50, 2))

        repository.getTopScores(TEST_PLAYER_ID, count = 50)

        assertEquals(listOf(second, first), repository.getCachedTopScores(TEST_PLAYER_ID, 50))
    }

    // endregion

    // region Топ для сравнения

    @Test
    fun `top scores come from the first network page and are cached`() = runTest {
        val scores = listOf(testScore(1, pp = 300.0), testScore(2, map = testMap("2".repeat(40)), pp = 200.0))
        network.scorePages[ScoreSort.Top to 1] =
            DataResult.Success(Page(scores, page = 1, itemsPerPage = 50, total = 2))

        val result = repository.getTopScores(TEST_PLAYER_ID, count = 50)

        assertEquals(DataResult.Success(scores), result)
        assertEquals(listOf(ScoresRequest(TEST_PLAYER_ID, ScoreSort.Top, page = 1, count = 50)), network.scoresRequests)
        assertEquals(scores[1], database.scoreDao().getScore(2)?.toModel())
    }

    @Test
    fun `top scores do not touch the paged list`() = runTest {
        network.scorePages[ScoreSort.Top to 1] =
            DataResult.Success(Page(listOf(testScore(1)), page = 1, itemsPerPage = 50, total = 1))

        repository.getTopScores(TEST_PLAYER_ID, count = 50)

        assertEquals(emptyList<ScoreWithMap>(), store.getScores(TEST_PLAYER_ID, ScoreSort.Top, limit = 10))
    }

    @Test
    fun `requested count is limited to one api page`() = runTest {
        repository.getTopScores(TEST_PLAYER_ID, count = 500)
        repository.getTopScores(TEST_PLAYER_ID, count = 0)

        assertEquals(listOf(ScoreRepository.MAX_TOP_SCORES, 1), network.scoresRequests.map { it.count })
    }

    @Test
    fun `top scores fall back to the cached top list`() = runTest {
        val first = testScore(1, pp = 100.0)
        val second = testScore(2, map = testMap("2".repeat(40)), pp = 300.0)
        store.savePage(TEST_PLAYER_ID, ScoreSort.Top, listOf(first, second), 0, nextPage = null, replace = true)
        // Поиск и список другого порядка в запас не идут.
        val searched = testScore(3, map = testMap("3".repeat(40)))
        val searchedList = listOf(searched)
        store.savePage(TEST_PLAYER_ID, ScoreSort.Top, searchedList, 0, nextPage = null, replace = true, search = "x")
        store.savePage(TEST_PLAYER_ID, ScoreSort.Recent, searchedList, 0, nextPage = null, replace = true)
        network.scorePages[ScoreSort.Top to 1] = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Success(listOf(first, second)), repository.getTopScores(TEST_PLAYER_ID, count = 50))
        assertEquals(DataResult.Success(listOf(first)), repository.getTopScores(TEST_PLAYER_ID, count = 1))
    }

    @Test
    fun `no cached top list means the error is shown`() = runTest {
        store.saveScores(listOf(testScore(1), testScore(2, map = testMap("2".repeat(40)))))
        network.scorePages[ScoreSort.Top to 1] = DataResult.Failure(DataError.Network)

        assertEquals(DataResult.Failure(DataError.Network), repository.getTopScores(TEST_PLAYER_ID, count = 50))
    }

    @Test
    fun `not found is not replaced with cached top scores`() = runTest {
        store.savePage(TEST_PLAYER_ID, ScoreSort.Top, listOf(testScore(1)), 0, nextPage = null, replace = true)
        network.scorePages[ScoreSort.Top to 1] = DataResult.Failure(DataError.NotFound)

        assertEquals(DataResult.Failure(DataError.NotFound), repository.getTopScores(TEST_PLAYER_ID, count = 50))
    }

    // endregion

    // region Сбой хранилища

    @Test
    fun `a storage failure while caching the top scores does not hide them`() = runTest {
        val scores = listOf(testScore(1))
        network.scorePages[ScoreSort.Top to 1] =
            DataResult.Success(Page(scores, page = 1, itemsPerPage = 50, total = 1))
        database.failWritesTo("scores")

        val result = repository.getTopScores(TEST_PLAYER_ID, count = 50)

        assertEquals(DataResult.Success(scores), result)
        assertEquals(1, log.warnings.size)
        // Время загрузки не записано: следующий вызов снова пойдёт в сеть.
        assertNull(repository.getCachedTopScores(TEST_PLAYER_ID, count = 50))
    }

    @Test
    fun `a storage failure while caching the score on the map does not hide it`() = runTest {
        store.saveScores(listOf(testScore(1, playerId = otherPlayer, map = map)))
        val fresh = testScore(2, map = map, pp = 310.0)
        network.scoreOnMap = DataResult.Success(fresh)
        database.failWritesTo("scores")

        assertEquals(DataResult.Success(fresh), repository.getScoreOnMap(TEST_PLAYER_ID, key))
        assertEquals(1, log.warnings.size)
    }

    @Test
    fun `a storage failure while storing the latest score is a Failure`() = runTest {
        network.scorePages[ScoreSort.Recent to 1] = DataResult.Success(Page(listOf(testScore(7)), 1, 1, total = 1))
        database.failWritesTo("scores")

        val result = repository.refreshLatestScore(TEST_PLAYER_ID)

        assertTrue("result is $result", (result as DataResult.Failure).error is DataError.Unknown)
    }

    @Test
    fun `a storage failure while reading a cached score is a Failure`() = runTest {
        database.openHelper.writableDatabase.execSQL("DROP TABLE scores")

        val result = repository.getScore(5)

        assertTrue("result is $result", (result as DataResult.Failure).error is DataError.Unknown)
    }

    // endregion
}
