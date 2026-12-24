package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.network.TestNetwork
import io.github.nahaichukplaton.blstats.core.network.assertFailure
import io.github.nahaichukplaton.blstats.core.network.assertSuccess
import io.github.nahaichukplaton.blstats.core.network.enqueueEmpty
import io.github.nahaichukplaton.blstats.core.network.enqueueFixture
import io.github.nahaichukplaton.blstats.core.network.enqueueJson
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

class BeatLeaderDataSourceTest {
    private val server = MockWebServer()
    private lateinit var dataSource: BeatLeaderDataSource

    private val playerId = "76561190000000001"
    private val secondPlayerId = "76561190000000002"
    private val fallingHash = "2dddd6672560cb2c1d4c689ff31b5ea58ef1641e"

    @BeforeEach
    fun setUp() {
        server.start()
        dataSource = TestNetwork(server).beatLeader
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun requestTarget(): String = server.takeRequest().url.run { encodedPath + "?" + (encodedQuery ?: "") }

    // region Поиск

    @Test
    fun `search parses players and page metadata`() = runTest {
        server.enqueueFixture("beatleader/players_search.json")

        val page = dataSource.searchPlayers("plat", page = 1, count = 3).assertSuccess()

        assertEquals("/players?search=plat&page=1&count=3", requestTarget())
        assertEquals(listOf("100001", "76561198048265283"), page.items.map { it.id })
        assertEquals("SampleUser", page.items[0].name)
        assertEquals(38157, page.items[0].rank)
        assertEquals(33, page.total)
        assertEquals(1, page.page)
        assertTrue(page.hasMore)
    }

    @Test
    fun `search without results gives an empty page`() = runTest {
        server.enqueueFixture("beatleader/players_search_empty.json")

        val page = dataSource.searchPlayers("zzzzzz").assertSuccess()

        assertEquals(emptyList<Nothing>(), page.items)
        assertEquals(0, page.total)
        assertFalse(page.hasMore)
    }

    @Test
    fun `top players are requested by pp without a search query`() = runTest {
        server.enqueueFixture("beatleader/players_top.json")

        val ranking = dataSource.getTopPlayers(count = 3).assertSuccess()

        assertEquals("/players?sortBy=pp&order=desc&page=1&count=3", requestTarget())
        assertEquals(listOf(1, 2, 3), ranking.items.map { it.rank })
        assertEquals("oermergeesh", ranking.items[0].name)
    }

    @Test
    fun `any page of the ranking can be requested and the size of the ranking is returned`() = runTest {
        server.enqueueFixture("beatleader/players_top.json")

        val ranking = dataSource.getTopPlayers(page = 7, count = 50).assertSuccess()

        assertEquals("/players?sortBy=pp&order=desc&page=7&count=50", requestTarget())
        assertEquals(329_688, ranking.total)
    }

    @Test
    fun `top players can be limited to one country`() = runTest {
        server.enqueueFixture("beatleader/players_fr.json")

        val players = dataSource.getTopPlayers(count = 3, country = "FR").assertSuccess().items

        assertEquals("/players?sortBy=pp&order=desc&page=1&count=3&countries=fr", requestTarget())
        assertEquals(listOf("FR", "FR", "FR"), players.map { it.country })
    }

    @Test
    fun `a blank country means no country filter`() = runTest {
        server.enqueueFixture("beatleader/players_fr.json")

        dataSource.getTopPlayers(count = 3, country = "  ").assertSuccess()

        assertEquals("/players?sortBy=pp&order=desc&page=1&count=3", requestTarget())
    }

    // endregion

    // region Подписки

    @Test
    fun `following list is mapped in server order`() = runTest {
        server.enqueueFixture("beatleader/player_following.json")

        val following = dataSource.getFollowing(playerId).assertSuccess()

        assertEquals("/player/$playerId/followers?type=Following&page=1&count=100", requestTarget())
        assertEquals(listOf(secondPlayerId, "76561198059961776"), following.map { it.id })
        assertEquals("Opponent", following[0].name)
        assertTrue(following[0].avatarUrl!!.startsWith("https://cdn.assets.beatleader.com/"))
        assertTrue(following[0].mutual)
        assertFalse(following[1].mutual)
    }

    @Test
    fun `followers list is mapped in server order`() = runTest {
        server.enqueueFixture("beatleader/player_followers.json")

        val followers = dataSource.getFollowers(playerId).assertSuccess()

        assertEquals("/player/$playerId/followers?type=Followers&page=1&count=100", requestTarget())
        assertEquals(listOf("76561198000000011", "76561198000000022"), followers.map { it.id })
        assertTrue(followers[0].mutual)
        assertFalse(followers[1].mutual)
    }

    @Test
    fun `following is read page by page until a short page`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 100))
        server.enqueueJson(followedPage(from = 100, size = 30))

        val following = dataSource.getFollowing(playerId).assertSuccess()

        assertEquals(130, following.size)
        assertEquals("76561198000000000", following.first().id)
        assertEquals("76561198000000129", following.last().id)
        assertEquals(2, server.requestCount)
        assertEquals("/player/$playerId/followers?type=Following&page=1&count=100", requestTarget())
        assertEquals("/player/$playerId/followers?type=Following&page=2&count=100", requestTarget())
    }

    @Test
    fun `limited following reads one page and stops at the limit`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 100))
        server.enqueueJson(followedPage(from = 100, size = 100))

        val following = dataSource.getFollowingLimited(playerId).assertSuccess()

        assertEquals(BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT, following.size)
        assertEquals("76561198000000000", following.first().id)
        assertEquals("76561198000000099", following.last().id)
        assertEquals(1, server.requestCount)
        assertEquals("/player/$playerId/followers?type=Following&page=1&count=100", requestTarget())
    }

    @Test
    fun `limited following keeps a short list and reports an error`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 3))
        assertEquals(3, dataSource.getFollowingLimited(playerId).assertSuccess().size)

        server.enqueueEmpty(500)
        dataSource.getFollowingLimited(playerId).assertFailure()
    }

    @Test
    fun `followers stop at the page cap`() = runTest {
        repeat(11) { server.enqueueJson(followedPage(from = it * 100, size = 100)) }

        val followers = dataSource.getFollowers(playerId).assertSuccess()

        assertEquals(1000, followers.size)
        assertEquals(10, server.requestCount)
        val pages = (1..10).map { requestTarget().substringAfter("page=").substringBefore("&") }
        assertEquals((1..10).map { it.toString() }, pages)
    }

    @Test
    fun `an error on a later page fails the whole request`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 100))
        server.enqueueEmpty(500)

        dataSource.getFollowing(playerId).assertFailure()
    }

    @Test
    fun `a player shifted onto two pages is listed once`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 100))
        server.enqueueJson(followedPage(from = 99, size = 2))

        val following = dataSource.getFollowing(playerId).assertSuccess()

        assertEquals(101, following.size)
        assertEquals(following.map { it.id }.distinct(), following.map { it.id })
        assertEquals("76561198000000100", following.last().id)
    }

    @Test
    fun `exactly one full page needs a second empty request`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 100))
        server.enqueueJson(followedPage(from = 0, size = 0))

        val following = dataSource.getFollowing(playerId).assertSuccess()

        assertEquals(100, following.size)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `player who follows nobody gives an empty list`() = runTest {
        server.enqueueJson(followedPage(from = 0, size = 0))

        val following = dataSource.getFollowing(playerId).assertSuccess()

        assertEquals(emptyList<Nothing>(), following)
    }

    private fun followedPage(from: Int, size: Int): String {
        val items = (from until from + size).joinToString(prefix = "[", postfix = "]") {
            val id = 76561198000000000L + it
            """{"id":"$id","alias":null,"name":"P$it","avatar":null,"count":1,"mutual":false}"""
        }
        return """{"metadata":{"itemsPerPage":100,"page":1,"total":$size},"data":$items}"""
    }

    // endregion

    // region Профиль

    @Test
    fun `player profile is mapped with clans and stats`() = runTest {
        server.enqueueFixture("beatleader/player.json")

        val player = dataSource.getPlayer(playerId).assertSuccess()

        assertEquals("/player/$playerId?", requestTarget())
        assertEquals(playerId, player.id)
        assertEquals("UA", player.country)
        assertEquals(8952.285, player.pp, 1e-3)
        assertEquals(8960, player.rank)
        assertEquals(41, player.countryRank)
        assertEquals("https://cdn.assets.beatleader.com/76561190000000001R2.png", player.avatarUrl)
        assertEquals(listOf("UKR", "BSUA"), player.clans.map { it.tag })
        assertEquals("#ffdd00", player.clans[0].color)

        val stats = checkNotNull(player.stats)
        assertEquals(7116.783, stats.accPp, 1e-3)
        assertEquals(934.32404, stats.passPp, 1e-3)
        assertEquals(901.18396, stats.techPp, 1e-3)
        assertEquals(8932.887, stats.lastWeekPp, 1e-3)
        assertEquals(8974, stats.lastWeekRank)
        assertEquals(41, stats.lastWeekCountryRank)
        assertEquals(0.83445626, stats.averageRankedAccuracy, 1e-6)
        assertEquals(356.37183, stats.topPp, 1e-3)
        assertEquals(148, stats.totalPlayCount)
        assertEquals(135, stats.rankedPlayCount)
    }

    @Test
    fun `unknown player is NotFound`() = runTest {
        server.enqueueEmpty(code = 404)

        assertEquals(DataResult.Failure(DataError.NotFound), dataSource.getPlayer("0"))
    }

    // endregion

    // region Скоры

    @Test
    fun `top scores request sorts by pp and maps the score with its map`() = runTest {
        server.enqueueFixture("beatleader/player_scores_top.json")

        val page = dataSource.getPlayerScores(playerId, ScoreSort.Top, page = 1, count = 3).assertSuccess()

        assertEquals("/player/$playerId/scores?sortBy=pp&order=desc&page=1&count=3", requestTarget())
        assertEquals(148, page.total)
        assertEquals(3, page.itemsPerPage)
        assertTrue(page.hasMore)
        assertEquals(listOf(35210741L, 35395298L, 35379521L), page.items.map { it.id })

        val score = page.items[0]
        assertEquals(playerId, score.playerId)
        assertEquals("b72491", score.leaderboardId)
        assertEquals(0.8797331, score.accuracy, 1e-6)
        assertEquals(356.37183, score.pp, 1e-3)
        assertEquals(1218, score.rank)
        assertEquals(listOf("PM"), score.modifiers)
        assertEquals(10, score.missedNotes)
        assertEquals(8, score.badCuts)
        assertFalse(score.fullCombo)
        assertEquals(310, score.maxCombo)
        assertEquals(1193899, score.baseScore)
        assertEquals(1193899, score.modifiedScore)
        assertEquals(0, score.bombCuts)
        assertEquals(0, score.wallsHit)
        assertEquals(0, score.pauses)
        assertEquals(Instant.ofEpochSecond(1792607977), score.postedAt)
        assertTrue(score.hasReplay)

        assertEquals(fallingHash, score.map.hash)
        assertEquals("Falling", score.map.name)
        assertEquals("Dropgun x Asketa & Natan Chaim", score.map.author)
        assertEquals("Teuflum", score.map.mapper)
        assertEquals("https://eu.cdn.beatsaver.com/$fallingHash.jpg", score.map.coverUrl)
        assertEquals(126.0, score.map.bpm)
        assertEquals(194.seconds, score.map.duration)
        assertNull(score.map.previewUrl)

        assertEquals(Difficulty.ExpertPlus, score.difficulty.difficulty)
        assertEquals("Standard", score.difficulty.mode)
        assertEquals(9.882462, checkNotNull(score.difficulty.stars), 1e-6)
        assertTrue(score.difficulty.ranked)
    }

    @Test
    fun `score counters for bombs, walls and pauses are mapped`() = runTest {
        server.enqueueJson(
            """
            {
              "metadata": {"itemsPerPage": 1, "page": 1, "total": 1},
              "data": [{
                "id": 1, "baseScore": 900, "modifiedScore": 950, "bombCuts": 2, "wallsHit": 3, "pauses": 4,
                "leaderboard": {
                  "id": "x1",
                  "song": {"hash": "abc", "name": "Song"},
                  "difficulty": {"value": 5, "modeName": "Standard"}
                }
              }]
            }
            """.trimIndent(),
        )

        val score = dataSource.getPlayerScores(playerId, ScoreSort.Top).assertSuccess().items.single()

        assertEquals(900, score.baseScore)
        assertEquals(950, score.modifiedScore)
        assertEquals(2, score.bombCuts)
        assertEquals(3, score.wallsHit)
        assertEquals(4, score.pauses)
    }

    // Значения из реального ответа: у части карт BeatLeader отдаёт длительность дробным числом.
    @Test
    fun `fractional song and difficulty durations are parsed`() = runTest {
        server.enqueueJson(
            """
            {
              "metadata": {"itemsPerPage": 2, "page": 1, "total": 2},
              "data": [
                {
                  "id": 1,
                  "leaderboard": {
                    "id": "x1",
                    "song": {"hash": "abc", "name": "Song", "duration": 172.94222222222223},
                    "difficulty": {"value": 9, "modeName": "Standard", "duration": 176.70385487528344}
                  }
                },
                {
                  "id": 2,
                  "leaderboard": {
                    "id": "x2",
                    "song": {"hash": "def", "name": "No song duration"},
                    "difficulty": {"value": 9, "modeName": "Standard", "duration": 176.70385487528344}
                  }
                }
              ]
            }
            """.trimIndent(),
        )

        val scores = dataSource.getPlayerScores(playerId, ScoreSort.Top).assertSuccess().items

        assertEquals(172.94222222222223.seconds, scores[0].map.duration)
        assertEquals(176.70385487528344.seconds, scores[1].map.duration)
    }

    @Test
    fun `recent scores request sorts by date`() = runTest {
        server.enqueueFixture("beatleader/player_scores_recent.json")

        val page = dataSource.getPlayerScores(playerId, ScoreSort.Recent, page = 2, count = 3).assertSuccess()

        assertEquals("/player/$playerId/scores?sortBy=date&order=desc&page=2&count=3", requestTarget())
        assertEquals(Instant.ofEpochSecond(1794509763), page.items[0].postedAt)
        assertEquals(page.items.sortedByDescending { it.postedAt }, page.items)
    }

    @Test
    fun `every sort sends its sortBy and order`() = runTest {
        val expected = mapOf(
            ScoreSort.Top to ("pp" to "desc"),
            ScoreSort.Recent to ("date" to "desc"),
            ScoreSort.Accuracy to ("acc" to "desc"),
            ScoreSort.Stars to ("stars" to "desc"),
            ScoreSort.Rank to ("rank" to "asc"),
            ScoreSort.Mistakes to ("mistakes" to "desc"),
            ScoreSort.Pauses to ("pauses" to "desc"),
        )
        assertEquals(ScoreSort.entries.toSet(), expected.keys)

        for ((sort, params) in expected) {
            server.enqueueFixture("beatleader/player_scores_empty_page.json")

            dataSource.getPlayerScores(playerId, sort)

            val url = server.takeRequest().url
            assertEquals(params.first, url.queryParameter("sortBy"), "sortBy of $sort")
            assertEquals(params.second, url.queryParameter("order"), "order of $sort")
        }
    }

    @Test
    fun `search is sent together with the sort`() = runTest {
        server.enqueueFixture("beatleader/player_scores_empty_page.json")

        dataSource.getPlayerScores(playerId, ScoreSort.Stars, search = "love")

        val url = server.takeRequest().url
        assertEquals("love", url.queryParameter("search"))
        assertEquals("stars", url.queryParameter("sortBy"))
        assertEquals("desc", url.queryParameter("order"))
    }

    @Test
    fun `no search parameter without a query`() = runTest {
        server.enqueueFixture("beatleader/player_scores_empty_page.json")

        dataSource.getPlayerScores(playerId, ScoreSort.Top)

        assertNull(server.takeRequest().url.queryParameter("search"))
    }

    @Test
    fun `page beyond the end is empty and has no more pages`() = runTest {
        server.enqueueFixture("beatleader/player_scores_empty_page.json")

        val page = dataSource.getPlayerScores(playerId, ScoreSort.Top, page = 999, count = 3).assertSuccess()

        assertEquals(emptyList<Nothing>(), page.items)
        assertEquals(148, page.total)
        assertFalse(page.hasMore)
    }

    @Test
    fun `page size is limited to what the api accepts`() = runTest {
        server.enqueueFixture("beatleader/player_scores_empty_page.json")
        server.enqueueFixture("beatleader/player_scores_empty_page.json")

        dataSource.getPlayerScores(playerId, ScoreSort.Top, page = 1, count = 500)
        dataSource.getPlayerScores(playerId, ScoreSort.Top, page = 1, count = 0)

        assertTrue(requestTarget().endsWith("count=100"))
        assertTrue(requestTarget().endsWith("count=1"))
    }

    @Test
    fun `scores of unknown player are NotFound`() = runTest {
        server.enqueueEmpty(code = 404)

        assertEquals(DataResult.Failure(DataError.NotFound), dataSource.getPlayerScores("0", ScoreSort.Top))
    }

    // endregion

    // region История

    @Test
    fun `rank history is ordered from old to new`() = runTest {
        server.enqueueFixture("beatleader/player_history.json")

        val history = dataSource.getRankHistory(playerId, days = 3).assertSuccess()

        assertEquals("/player/$playerId/history?count=3", requestTarget())
        assertEquals(listOf(1794355200L, 1794441600L, 1794528000L), history.map { it.timestamp.epochSecond })
        assertEquals(listOf(8964, 8963, 8960), history.map { it.rank })
        assertEquals(8952.285, history.last().pp, 1e-3)
        assertEquals(41, history.last().countryRank)
        assertEquals(0.8344563, history.last().averageRankedAccuracy, 1e-6)
    }

    @Test
    fun `rank history keeps one point per timestamp`() = runTest {
        server.enqueueJson(
            """
            [
              {"timestamp": 200, "playerId": "$playerId", "rank": 12},
              {"timestamp": 100, "playerId": "$playerId", "rank": 10},
              {"timestamp": 200, "playerId": "$playerId", "rank": 11},
              {"timestamp": 300, "playerId": "$playerId", "rank": 13}
            ]
            """.trimIndent(),
        )

        val history = dataSource.getRankHistory(playerId, days = 4).assertSuccess()

        assertEquals(listOf(100L, 200L, 300L), history.map { it.timestamp.epochSecond })
        assertEquals(listOf(10, 12, 13), history.map { it.rank })
    }

    @Test
    fun `history of unknown player is empty instead of one zero point`() = runTest {
        server.enqueueFixture("beatleader/player_history_unknown_player.json")

        assertEquals(emptyList<Nothing>(), dataSource.getRankHistory("0", days = 50).assertSuccess())
    }

    // endregion

    // region Скор на карте

    private val moonfall = MapInfo(
        hash = "4E113BAF37B911240D313DA330830FB873D3AB78",
        name = "Moonfall",
        subName = "",
        author = "Author",
        mapper = "Mapper",
        coverUrl = null,
        bpm = 150.0,
        duration = 180.seconds,
    )
    private val expertPlus = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 9.0, ranked = true)

    @Test
    fun `score on map uses the map passed by the caller`() = runTest {
        server.enqueueFixture("beatleader/score_on_map_second.json")

        val score = checkNotNull(dataSource.getScoreOnMap(secondPlayerId, moonfall, expertPlus).assertSuccess())

        assertEquals("/score/$secondPlayerId/${moonfall.hash}/ExpertPlus/Standard?", requestTarget())
        assertEquals(35578778L, score.id)
        assertEquals(secondPlayerId, score.playerId)
        assertEquals("34e1091", score.leaderboardId)
        assertEquals(0.8466111, score.accuracy, 1e-6)
        assertEquals(317.92947, score.pp, 1e-3)
        assertEquals(704, score.rank)
        assertEquals(emptyList<String>(), score.modifiers)
        assertEquals(11, score.missedNotes)
        assertEquals(14, score.badCuts)
        assertEquals(219, score.maxCombo)
        assertEquals(1133100, score.baseScore)
        assertEquals(1133100, score.modifiedScore)
        assertEquals(1, score.pauses)
        assertEquals(Instant.ofEpochSecond(1794341229), score.postedAt)
        assertTrue(score.hasReplay)
        assertEquals(moonfall, score.map)
        assertEquals(expertPlus, score.difficulty)
    }

    @Test
    fun `map not played by the player is a success with null`() = runTest {
        server.enqueueEmpty(code = 404)

        assertEquals(DataResult.Success(null), dataSource.getScoreOnMap(secondPlayerId, moonfall, expertPlus))
    }

    // endregion

    // region Ошибки

    @Test
    fun `server error is Unknown`() = runTest {
        server.enqueueEmpty(code = 500)

        val error = dataSource.getPlayer(playerId).assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `bad request with plain text body is Unknown`() = runTest {
        server.enqueueJson("Please use `count` value in range of 0 to 100", code = 400)

        val error = dataSource.searchPlayers("plat").assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `malformed json is Unknown`() = runTest {
        server.enqueueJson("""{"id": """)

        val error = dataSource.getPlayer(playerId).assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `json without required fields is Unknown`() = runTest {
        server.enqueueJson("""{"metadata": null}""")

        val error = dataSource.searchPlayers("plat").assertFailure()

        assertInstanceOf(DataError.Unknown::class.java, error)
    }

    @Test
    fun `connection failure is Network`() = runTest {
        server.close()

        assertEquals(DataResult.Failure(DataError.Network), dataSource.getPlayer(playerId))
    }

    // endregion
}
