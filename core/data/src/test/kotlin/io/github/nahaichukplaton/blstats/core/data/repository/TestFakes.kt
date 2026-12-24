package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.database.BlStatsDatabase
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import io.github.nahaichukplaton.blstats.core.network.beatleader.ScoreStatsDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal fun inMemoryDatabase(): BlStatsDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BlStatsDatabase::class.java)
        .allowMainThreadQueries()
        .build()

/** [DataLog], который запоминает сбои: `android.util.Log` в JVM-тестах недоступен. */
internal class RecordingDataLog : DataLog {
    val warnings = mutableListOf<Pair<String, Throwable>>()

    override fun warn(message: String, error: Throwable) {
        warnings += message to error
    }
}

/**
 * Любая запись в [table] падает с `SQLiteException`, как при полном диске; чтение работает.
 * Не `DROP TABLE`: тесту часто нужно, чтобы кэш читался, а писаться не мог.
 */
internal fun BlStatsDatabase.failWritesTo(table: String) {
    listOf("INSERT", "UPDATE", "DELETE").forEach { operation ->
        openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_${operation}_$table BEFORE $operation ON `$table` " +
                "BEGIN SELECT RAISE(ABORT, 'database or disk is full'); END",
        )
    }
}

/** DataStore, чтение которого работает, а любая запись падает с [error]. */
internal class WriteFailingPreferences(private val error: Throwable) : DataStore<Preferences> {
    override val data: Flow<Preferences> = flowOf(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = throw error
}

internal const val TEST_PLAYER_ID = "76561190000000001"

internal fun testMap(hash: String = "1111111111111111111111111111111111111111") = MapInfo(
    hash = hash,
    name = "Song $hash",
    subName = "",
    author = "Author",
    mapper = "Mapper",
    coverUrl = "https://example.com/$hash.jpg",
    bpm = 126.0,
    duration = 194.seconds,
)

internal val testDifficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 9.88, ranked = true)

internal fun testScore(
    id: Long,
    playerId: String = TEST_PLAYER_ID,
    map: MapInfo = testMap(),
    pp: Double = 300.0,
) = Score(
    id = id,
    playerId = playerId,
    leaderboardId = "lb$id",
    map = map,
    difficulty = testDifficulty,
    accuracy = 0.8797331,
    pp = pp,
    rank = 1218,
    modifiers = listOf("PM"),
    missedNotes = 10,
    badCuts = 8,
    fullCombo = false,
    maxCombo = 310,
    baseScore = 1_193_899,
    modifiedScore = 1_193_899,
    bombCuts = 0,
    wallsHit = 0,
    pauses = 1,
    postedAt = Instant.ofEpochSecond(1_792_000_000 + id),
    hasReplay = true,
)

internal fun testScoreStats(): ScoreStats {
    val hand = HandStats(
        averageCut = 106.0,
        misses = 5,
        badCuts = 4,
        bombCuts = 0,
        timing = 0.03,
        preswing = 1.2,
        postswing = 1.2,
    )
    return ScoreStats(
        left = hand,
        right = hand,
        gridAccuracy = List(ScoreStats.GRID_COLUMNS * ScoreStats.GRID_ROWS) { 105.0 },
        fcAccuracy = 0.93,
        accuracyGraph = listOf(1.0, 0.9, 0.88),
        maxCombo = 310,
        pauseCount = 1,
        pauseDuration = Duration.ZERO,
        won = true,
        failTime = null,
    )
}

/** Запрос страницы скоров, который дошёл до сети. */
internal data class ScoresRequest(
    val playerId: String,
    val sort: ScoreSort,
    val page: Int,
    val count: Int,
    val search: String? = null,
)

/** Запрос скора на карте, который дошёл до сети. */
internal data class ScoreOnMapRequest(val playerId: String, val map: MapInfo, val difficulty: MapDifficulty)

/** Запрос страницы рейтинга, который дошёл до сети. */
internal data class TopPlayersRequest(val page: Int, val count: Int, val country: String?)

/**
 * Сетевой источник с заранее заданными ответами.
 *
 * Чего нет в ответах: игрок и скор — `NotFound`, страница скоров — пустая, скор на карте — «не играл».
 */
internal class FakeBeatLeaderDataSource : BeatLeaderDataSource {
    val players = mutableMapOf<String, DataResult<Player>>()
    val history = mutableMapOf<String, DataResult<List<RankHistoryPoint>>>()
    var searchResult: DataResult<Page<Player>> = DataResult.Success(Page(emptyList(), 1, 50, 0))
    val scorePages = mutableMapOf<Pair<ScoreSort, Int>, DataResult<Page<Score>>>()
    val searchPages = mutableMapOf<Triple<ScoreSort, String, Int>, DataResult<Page<Score>>>()
    val scoresById = mutableMapOf<Long, DataResult<Score>>()
    var scoreOnMap: DataResult<Score?> = DataResult.Success(null)

    /** Пока не завершён, страницы скоров не отвечают: тест сам решает, когда сеть «ответит». */
    var scoresGate: CompletableDeferred<Unit>? = null

    /** Страница скоров игрока; приоритетнее [scorePages]. */
    val scoresByPlayer = mutableMapOf<String, DataResult<Page<Score>>>()

    /** Пока не завершён, скоры этого игрока не отвечают. */
    val playerScoresGates = mutableMapOf<String, CompletableDeferred<Unit>>()

    /** Сколько запросов страниц скоров сейчас ждут ответа. */
    val scoresInFlight = MutableStateFlow(0)

    var maxScoresInFlight = 0
        private set

    val following = mutableMapOf<String, DataResult<List<FollowedPlayer>>>()
    val followers = mutableMapOf<String, DataResult<List<FollowedPlayer>>>()
    var topPlayers: DataResult<Page<Player>> = DataResult.Success(Page(emptyList(), 1, 50, 0))

    val playerRequests = mutableListOf<String>()
    val searchQueries = mutableListOf<String>()
    val followingRequests = mutableListOf<String>()
    val limitedFollowingRequests = mutableListOf<String>()
    val followersRequests = mutableListOf<String>()
    val historyRequests = mutableListOf<Pair<String, Int>>()
    val scoresRequests = mutableListOf<ScoresRequest>()
    val scoreByIdRequests = mutableListOf<Long>()
    val scoreOnMapRequests = mutableListOf<ScoreOnMapRequest>()

    override suspend fun searchPlayers(query: String, page: Int, count: Int): DataResult<Page<Player>> {
        searchQueries += query
        return searchResult
    }

    override suspend fun getPlayer(id: String): DataResult<Player> {
        playerRequests += id
        return players[id] ?: DataResult.Failure(DataError.NotFound)
    }

    override suspend fun getFollowing(playerId: String): DataResult<List<FollowedPlayer>> {
        followingRequests += playerId
        return following[playerId] ?: DataResult.Success(emptyList())
    }

    /** Как настоящий: отдаёт не больше [BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT] первых подписок. */
    override suspend fun getFollowingLimited(playerId: String): DataResult<List<FollowedPlayer>> {
        limitedFollowingRequests += playerId
        return (following[playerId] ?: DataResult.Success(emptyList())).let { result ->
            if (result is DataResult.Success) {
                DataResult.Success(result.data.take(BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT))
            } else {
                result
            }
        }
    }

    override suspend fun getFollowers(playerId: String): DataResult<List<FollowedPlayer>> {
        followersRequests += playerId
        return followers[playerId] ?: DataResult.Success(emptyList())
    }

    val topPlayersRequests = mutableListOf<TopPlayersRequest>()

    override suspend fun getTopPlayers(page: Int, count: Int, country: String?): DataResult<Page<Player>> {
        topPlayersRequests += TopPlayersRequest(page, count, country)
        return topPlayers
    }

    override suspend fun getPlayerScores(
        playerId: String,
        sort: ScoreSort,
        page: Int,
        count: Int,
        search: String?,
    ): DataResult<Page<Score>> {
        scoresRequests += ScoresRequest(playerId, sort, page, count, search)
        scoresInFlight.update { it + 1 }
        maxScoresInFlight = maxOf(maxScoresInFlight, scoresInFlight.value)
        try {
            scoresGate?.await()
            playerScoresGates[playerId]?.await()
        } finally {
            scoresInFlight.update { it - 1 }
        }
        scoresByPlayer[playerId]?.let { return it }
        val pages = if (search == null) scorePages[sort to page] else searchPages[Triple(sort, search, page)]
        return pages ?: DataResult.Success(Page(emptyList(), page, count, total = 0))
    }

    override suspend fun getScore(scoreId: Long): DataResult<Score> {
        scoreByIdRequests += scoreId
        return scoresById[scoreId] ?: DataResult.Failure(DataError.NotFound)
    }

    override suspend fun getRankHistory(playerId: String, days: Int): DataResult<List<RankHistoryPoint>> {
        historyRequests += playerId to days
        return history[playerId] ?: DataResult.Success(emptyList())
    }

    override suspend fun getScoreOnMap(
        playerId: String,
        map: MapInfo,
        difficulty: MapDifficulty,
    ): DataResult<Score?> {
        scoreOnMapRequests += ScoreOnMapRequest(playerId, map, difficulty)
        return scoreOnMap
    }
}

internal class FakeScoreStatsDataSource : ScoreStatsDataSource {
    val stats = mutableMapOf<Long, DataResult<ScoreStats>>()

    override suspend fun getScoreStats(scoreId: Long): DataResult<ScoreStats> =
        stats[scoreId] ?: DataResult.Failure(DataError.NotFound)
}
