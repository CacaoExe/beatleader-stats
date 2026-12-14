package io.github.nahaichukplaton.blstats.core.data.notification

import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Score
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

private const val OWNER = "owner"
private const val BIZZY = "bizzy"
private const val CAT = "cat"
private val T0: Instant = Instant.parse("2026-12-01T10:00:00Z")

class NotificationDetectorTest {
    private val detector = NotificationDetector(maxAlerts = 3, maxLookups = 4)
    private val lookup = FakeLookup()

    private suspend fun detect(
        feed: List<FollowedScore>,
        baselines: Map<String, PlayerBaseline>,
        settings: NotificationSettings = NotificationSettings(enabled = true),
    ) = detector.detect(OWNER, settings, feed, baselines, lookup)

    private fun baselineAt(minutes: Long, id: Long = 1, maxPp: Double = 0.0) =
        PlayerBaseline(T0.plusSeconds(minutes * 60), id, maxPp)

    @Test
    fun `first run only sets the baseline and sends nothing`() = runTest {
        val feed = listOf(followed(10, BIZZY, minutes = 5, pp = 300.0), followed(11, CAT, minutes = 6))

        val result = detect(feed, baselines = emptyMap())

        assertTrue(result.shown.isEmpty())
        assertEquals(setOf(BIZZY, CAT), result.baselines.keys)
        assertEquals(baselineAt(5, id = 10, maxPp = 300.0), result.baselines[BIZZY])
    }

    @Test
    fun `a newly followed player gets a baseline without alerts`() = runTest {
        val result = detect(
            listOf(followed(10, BIZZY, minutes = 5), followed(20, CAT, minutes = 9)),
            baselines = mapOf(BIZZY to baselineAt(5, id = 10)),
        )

        assertTrue(result.shown.isEmpty())
        assertEquals(baselineAt(9, id = 20), result.baselines[CAT])
    }

    @Test
    fun `a score newer than the baseline gives a new score alert`() = runTest {
        val newer = followed(11, BIZZY, minutes = 8)

        val result = detect(listOf(followed(10, BIZZY, minutes = 5), newer), mapOf(BIZZY to baselineAt(5, id = 10)))

        assertEquals(listOf(NotificationAlert(NotificationType.NewScore, newer)), result.shown)
        assertEquals(baselineAt(8, id = 11), result.baselines[BIZZY])
    }

    @Test
    fun `an already seen score does not alert twice`() = runTest {
        val feed = listOf(followed(11, BIZZY, minutes = 8))

        val result = detect(feed, mapOf(BIZZY to baselineAt(8, id = 11)))

        assertTrue(result.shown.isEmpty())
    }

    @Test
    fun `my own scores in the feed are ignored`() = runTest {
        val result = detect(listOf(followed(11, OWNER, minutes = 8)), baselines = emptyMap())

        assertTrue(result.baselines.isEmpty())
    }

    @Test
    fun `a followed score that beats mine on a ranked map by pp is a beaten alert`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, pp = 320.0, accuracy = 0.954)
        val mine = score(1, OWNER, minutes = 1, pp = 300.0, accuracy = 0.948)
        lookup.mine[theirs.score.key] = mine

        val result = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5, maxPp = 1000.0)))

        assertEquals(listOf(NotificationAlert(NotificationType.BeatenScore, theirs, mine)), result.shown)
    }

    @Test
    fun `on an unranked map the modified score decides`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, ranked = false, modifiedScore = 900_000)
        lookup.mine[theirs.score.key] = score(1, OWNER, minutes = 1, ranked = false, modifiedScore = 950_000)

        val worse = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5)))
        assertEquals(NotificationType.NewScore, worse.shown.single().type)

        lookup.mine[theirs.score.key] = score(1, OWNER, minutes = 1, ranked = false, modifiedScore = 800_000)
        val better = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5)))
        assertEquals(NotificationType.BeatenScore, better.shown.single().type)
    }

    @Test
    fun `a map that I have not played is not a beaten alert`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, pp = 100.0)

        val result = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5, maxPp = 500.0)))

        assertEquals(NotificationType.NewScore, result.shown.single().type)
    }

    @Test
    fun `a score with a higher pp than the player's best is a top pp alert once confirmed`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, pp = 420.0)
        lookup.best[BIZZY] = theirs.score

        val result = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5, maxPp = 400.0)))

        assertEquals(NotificationType.TopPpPlay, result.shown.single().type)
        assertEquals(420.0, result.baselines.getValue(BIZZY).maxPp)
    }

    @Test
    fun `a higher pp than the recent scores is not enough when an older play is better`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, pp = 420.0)
        lookup.best[BIZZY] = score(99, BIZZY, minutes = -5000, pp = 600.0)

        val result = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5, maxPp = 400.0)))

        assertEquals(NotificationType.NewScore, result.shown.single().type)
    }

    @Test
    fun `a score below the known best pp is not even looked up`() = runTest {
        val result = detect(
            listOf(followed(11, BIZZY, minutes = 8, pp = 100.0)),
            mapOf(BIZZY to baselineAt(5, maxPp = 400.0)),
        )

        assertEquals(NotificationType.NewScore, result.shown.single().type)
        assertTrue(lookup.bestRequests.isEmpty())
    }

    @Test
    fun `one score gives one alert, beaten before top pp before new score`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, pp = 420.0)
        lookup.best[BIZZY] = theirs.score
        lookup.mine[theirs.score.key] = score(1, OWNER, minutes = 1, pp = 300.0)

        val result = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5, maxPp = 400.0)))

        assertEquals(listOf(NotificationType.BeatenScore), result.shown.map { it.type })
        assertTrue(lookup.bestRequests.isEmpty())
    }

    @Test
    fun `disabled types fall through to the next enabled one`() = runTest {
        val theirs = followed(11, BIZZY, minutes = 8, pp = 420.0)
        lookup.best[BIZZY] = theirs.score
        lookup.mine[theirs.score.key] = score(1, OWNER, minutes = 1, pp = 300.0)
        val settings = NotificationSettings(enabled = true, types = setOf(NotificationType.TopPpPlay))

        val result = detect(listOf(theirs), mapOf(BIZZY to baselineAt(5, maxPp = 400.0)), settings)

        assertEquals(listOf(NotificationType.TopPpPlay), result.shown.map { it.type })
        assertTrue(lookup.mineRequests.isEmpty())
    }

    @Test
    fun `a new score without an enabled type for it gives no alert but moves the baseline`() = runTest {
        val settings = NotificationSettings(enabled = true, types = setOf(NotificationType.BeatenScore))

        val result = detect(listOf(followed(11, BIZZY, minutes = 8)), mapOf(BIZZY to baselineAt(5)), settings)

        assertTrue(result.shown.isEmpty())
        assertEquals(baselineAt(8, id = 11), result.baselines[BIZZY])
    }

    @Test
    fun `nothing is sent while the master switch is off`() = runTest {
        val result = detect(
            listOf(followed(11, BIZZY, minutes = 8)),
            mapOf(BIZZY to baselineAt(5)),
            NotificationSettings(enabled = false),
        )

        assertTrue(result.shown.isEmpty())
    }

    @Test
    fun `no more than the cap are sent and the rest is counted, newest first`() = runTest {
        val feed = (1L..5L).map { followed(100 + it, BIZZY, minutes = 10 + it) }

        val result = detect(feed, mapOf(BIZZY to baselineAt(5)))

        assertEquals(listOf(105L, 104L, 103L), result.shown.map { it.followed.score.id })
        assertEquals(listOf(105L, 104L, 103L, 102L, 101L), result.all.map { it.followed.score.id })
        assertEquals(2, result.overflow)
        assertEquals(105L, result.baselines.getValue(BIZZY).lastScoreId)
    }

    @Test
    fun `with nothing over the cap all equals shown and there is no overflow`() = runTest {
        val feed = listOf(followed(11, BIZZY, minutes = 8), followed(12, BIZZY, minutes = 9))

        val result = detect(feed, mapOf(BIZZY to baselineAt(5)))

        assertEquals(result.all, result.shown)
        assertEquals(0, result.overflow)
    }

    @Test
    fun `the number of lookups per run is limited`() = runTest {
        val players = (1..6).map { "p$it" }
        val feed = players.mapIndexed { i, id -> followed(200L + i, id, minutes = 20L + i, pp = 100.0, hash = "map$i") }
        val baselines = players.associateWith { baselineAt(5, maxPp = 1000.0) }
        feed.forEach { lookup.mine[it.score.key] = null }

        val result = NotificationDetector(maxAlerts = 10, maxLookups = 4)
            .detect(OWNER, NotificationSettings(enabled = true), feed, baselines, lookup)

        assertEquals(6, result.all.size)
        assertEquals(4, lookup.mineRequests.size)
    }

    @Test
    fun `the same map is looked up once for several players`() = runTest {
        val feed = listOf(followed(11, BIZZY, minutes = 8, pp = 10.0), followed(12, CAT, minutes = 9, pp = 10.0))

        detect(feed, mapOf(BIZZY to baselineAt(5, maxPp = 99.0), CAT to baselineAt(5, maxPp = 99.0)))

        assertEquals(1, lookup.mineRequests.size)
    }

    @Test
    fun `baselines of players missing from the feed are kept`() = runTest {
        val result = detect(emptyList(), mapOf(CAT to baselineAt(5)))

        assertEquals(baselineAt(5), result.baselines[CAT])
        assertNull(result.baselines[BIZZY])
    }
}

private class FakeLookup : ScoreLookup {
    val mine = mutableMapOf<LeaderboardKey, Score?>()
    val best = mutableMapOf<String, Score?>()
    val mineRequests = mutableListOf<LeaderboardKey>()
    val bestRequests = mutableListOf<String>()

    override suspend fun myScoreOn(key: LeaderboardKey): Score? {
        mineRequests += key
        return mine[key]
    }

    override suspend fun bestScoreOf(playerId: String): Score? {
        bestRequests += playerId
        return best[playerId]
    }
}

@Suppress("LongParameterList")
private fun followed(
    id: Long,
    playerId: String,
    minutes: Long,
    pp: Double = 0.0,
    accuracy: Double = 0.95,
    ranked: Boolean = pp > 0,
    modifiedScore: Int = 1_000_000,
    hash: String = "ABCDEF",
) = FollowedScore(
    score = score(id, playerId, minutes, pp, accuracy, ranked, modifiedScore, hash),
    player = FollowedPlayer(playerId, name = playerId, avatarUrl = null, mutual = false),
)

@Suppress("LongParameterList")
private fun score(
    id: Long,
    playerId: String,
    minutes: Long,
    pp: Double = 0.0,
    accuracy: Double = 0.95,
    ranked: Boolean = pp > 0,
    modifiedScore: Int = 1_000_000,
    hash: String = "ABCDEF",
) = Score(
    id = id,
    playerId = playerId,
    leaderboardId = "lb",
    map = MapInfo(hash, "Song", "", "Artist", "Mapper", null, 120.0, 100.seconds),
    difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = if (ranked) 8.0 else null, ranked = ranked),
    accuracy = accuracy,
    pp = pp,
    rank = 1,
    modifiers = emptyList(),
    missedNotes = 0,
    badCuts = 0,
    fullCombo = true,
    maxCombo = 500,
    baseScore = modifiedScore,
    modifiedScore = modifiedScore,
    bombCuts = 0,
    wallsHit = 0,
    pauses = 0,
    postedAt = T0.plusSeconds(minutes * 60),
    hasReplay = true,
)
