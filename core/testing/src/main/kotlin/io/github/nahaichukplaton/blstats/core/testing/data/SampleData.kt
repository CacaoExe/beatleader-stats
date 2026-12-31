package io.github.nahaichukplaton.blstats.core.testing.data

import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/**
 * Выдуманные данные для фейковых репозиториев, превью и тестов.
 *
 * Два игрока, три карты. Alice играла все три, Bob — вторую и третью: есть и общие карты,
 * и карта, которую играл только один.
 */
@Suppress("MagicNumber")
object SampleData {
    private val day0: Instant = Instant.parse("2026-11-01T00:00:00Z")
    private const val SECONDS_IN_DAY = 86_400L

    val alice = Player(
        id = "76561190000000001",
        name = "Alice",
        avatarUrl = null,
        country = "UA",
        pp = 9120.5,
        rank = 8450,
        countryRank = 210,
        clans = listOf(Clan(id = 1, tag = "DEMO", color = "#ffdd00")),
        stats = PlayerStats(
            accPp = 6100.0,
            passPp = 2200.0,
            techPp = 820.5,
            lastWeekPp = 9050.0,
            lastWeekRank = 8600,
            lastWeekCountryRank = 215,
            averageRankedAccuracy = 0.8912,
            topPp = 356.4,
            totalPlayCount = 148,
            rankedPlayCount = 120,
        ),
    )

    val bob = Player(
        id = "76561190000000002",
        name = "Bob",
        avatarUrl = null,
        country = "UA",
        pp = 8600.0,
        rank = 9880,
        countryRank = 245,
        stats = PlayerStats(
            accPp = 5700.0,
            passPp = 2150.0,
            techPp = 750.0,
            lastWeekPp = 8610.0,
            lastWeekRank = 9870,
            lastWeekCountryRank = 244,
            averageRankedAccuracy = 0.8655,
            topPp = 329.2,
            totalPlayCount = 264,
            rankedPlayCount = 190,
        ),
    )

    val players: List<Player> = listOf(alice, bob)

    val maps: List<MapInfo> = listOf(
        map(hash = "1111111111111111111111111111111111111111", name = "Falling Stars", bpm = 175.0, seconds = 214),
        map(hash = "2222222222222222222222222222222222222222", name = "Moonlight Run", bpm = 190.0, seconds = 187),
        map(hash = "3333333333333333333333333333333333333333", name = "Quiet Garden", bpm = 128.0, seconds = 243),
    )

    /** Окна превью по hash карты. */
    val previewWindows: Map<String, PreviewWindow> = mapOf(
        maps[0].hash to PreviewWindow(start = 42.seconds, duration = 10.seconds),
        maps[1].hash to PreviewWindow(start = 61.5.seconds, duration = 12.seconds),
        maps[2].hash to PreviewWindow(start = 12.seconds, duration = 10.seconds),
    )

    private val expertPlus = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true)
    private val expert = MapDifficulty(Difficulty.Expert, mode = "Standard", stars = 8.1, ranked = true)
    private val unrankedHard = MapDifficulty(Difficulty.Hard, mode = "Standard", stars = null, ranked = false)

    /** Карты из [maps] в списке карт: рейтинговая с двумя сложностями, рейтинговая и обычная. */
    val beatMaps: List<BeatMap> = listOf(
        beatMap("a1", maps[0], daysAgo = 3, expert, expertPlus),
        beatMap("a2", maps[1], daysAgo = 2, expert),
        beatMap("a3", maps[2], daysAgo = 1, unrankedHard),
    )

    /** [beatMaps] в подборке [kind]: числа есть в тех же подборках, что и у сервера. */
    fun trendingMaps(kind: TrendingKind): List<TrendingMap> = beatMaps.mapIndexed { index, map ->
        when (kind) {
            TrendingKind.Today, TrendingKind.Week, TrendingKind.NewPopular ->
                TrendingMap(map, plays = 50 - index * 10, upvotes = null)
            TrendingKind.TopVoted -> TrendingMap(map, plays = null, upvotes = null)
            TrendingKind.BeatSaver -> TrendingMap(map, plays = null, upvotes = 100 - index * 10)
        }
    }

    val featuredPlaylists: List<FeaturedPlaylist> = listOf(
        FeaturedPlaylist(
            id = 101,
            title = "Demo Pack",
            description = "Three demo maps",
            coverUrl = null,
            mapCount = 4,
            owner = "Demo Team",
            ownerAvatarUrl = null,
            ownerUrl = "https://example.com/team",
        ),
    )

    /** Событие с картами и лидером и событие без них. */
    val events: List<BeatLeaderEvent> = listOf(
        BeatLeaderEvent(
            id = 2,
            name = "Demo Cup",
            description = "Play the demo maps",
            imageUrl = null,
            endsAt = day0.plusSeconds(SECONDS_IN_DAY),
            playlistId = 101,
            scoreUnit = EventScoreUnit.Pp,
            playerCount = 5,
            leader = bob,
        ),
        BeatLeaderEvent(
            id = 1,
            name = "Demo Contest",
            description = "",
            imageUrl = null,
            endsAt = day0.minusSeconds(SECONDS_IN_DAY),
            playlistId = null,
            scoreUnit = EventScoreUnit.Points,
            playerCount = 0,
            leader = null,
        ),
    )

    /** Места в событии намеренно обратны мировым. */
    val eventParticipants: List<EventParticipant> = listOf(
        participant(bob, score = 900.0, rank = 1),
        participant(alice, score = 850.0, rank = 2),
    )

    /** Порядок по дате намеренно не совпадает с порядком по pp. */
    val scores: List<Score> = listOf(
        score(1, alice, maps[0], expertPlus, accuracy = 0.8797, pp = 356.4, daysAgo = 9, fullCombo = false),
        score(2, alice, maps[1], expert, accuracy = 0.9312, pp = 301.7, daysAgo = 1, fullCombo = true),
        score(3, alice, maps[2], unrankedHard, accuracy = 0.9655, pp = 0.0, daysAgo = 4, fullCombo = true),
        score(4, bob, maps[1], expert, accuracy = 0.9105, pp = 280.3, daysAgo = 2, fullCombo = false),
        score(5, bob, maps[2], unrankedHard, accuracy = 0.9701, pp = 0.0, daysAgo = 6, fullCombo = true),
    )

    /** История ранга за 10 дней, от новых точек к старым — как отдаёт API. */
    fun rankHistory(playerId: String): List<RankHistoryPoint> {
        val player = players.firstOrNull { it.id == playerId } ?: return emptyList()
        return (0 until HISTORY_DAYS).map { daysAgo ->
            RankHistoryPoint(
                timestamp = day0.minusSeconds(daysAgo * SECONDS_IN_DAY),
                pp = player.pp - daysAgo * 12.5,
                rank = player.rank + daysAgo * 15,
                countryRank = player.countryRank + daysAgo,
                averageRankedAccuracy = 0.88,
            )
        }
    }

    private const val HISTORY_DAYS = 10
    private const val MAX_SCORE = 1_357_115

    /** Скорстаты для скора из [scores]; `null` для неизвестного ID. */
    fun scoreStats(scoreId: Long): ScoreStats? {
        val score = scores.firstOrNull { it.id == scoreId } ?: return null
        val seconds = score.map.duration.inWholeSeconds.toInt()
        return ScoreStats(
            left = HandStats(
                averageCut = 105.9,
                misses = score.missedNotes / 2,
                badCuts = score.badCuts,
                bombCuts = 0,
                timing = 0.034,
                preswing = 1.21,
                postswing = 1.19,
            ),
            right = HandStats(
                averageCut = 107.9,
                misses = score.missedNotes - score.missedNotes / 2,
                badCuts = 0,
                bombCuts = score.bombCuts,
                timing = 0.026,
                preswing = 1.25,
                postswing = 1.25,
            ),
            gridAccuracy = List(ScoreStats.GRID_COLUMNS * ScoreStats.GRID_ROWS) { cell -> 104.0 + cell * 0.5 },
            fcAccuracy = (score.accuracy + 0.03).coerceAtMost(1.0),
            accuracyGraph = List(seconds) { second -> 1.0 - (1.0 - score.accuracy) * second / seconds },
            maxCombo = score.maxCombo,
            pauseCount = score.pauses,
            pauseDuration = (score.pauses * 5).seconds,
            won = true,
            failTime = null,
        )
    }

    private fun beatMap(id: String, info: MapInfo, daysAgo: Long, vararg difficulties: MapDifficulty) = BeatMap(
        id = id,
        info = info,
        uploadedAt = day0.minusSeconds(daysAgo * SECONDS_IN_DAY),
        difficulties = difficulties.map { BeatMapDifficulty("$id-${it.difficulty}", it, attempts = 100) },
    )

    private fun participant(player: Player, score: Double, rank: Int) = EventParticipant(
        id = player.id,
        name = player.name,
        avatarUrl = player.avatarUrl,
        country = player.country,
        score = score,
        rank = rank,
        countryRank = rank,
    )

    private fun map(hash: String, name: String, bpm: Double, seconds: Int) = MapInfo(
        hash = hash,
        name = name,
        subName = "",
        author = "Demo Artist",
        mapper = "Demo Mapper",
        coverUrl = null,
        bpm = bpm,
        duration = seconds.seconds,
        previewUrl = "https://example.com/$hash.mp3",
        downloadUrl = "https://example.com/$hash.zip",
    )

    @Suppress("LongParameterList")
    private fun score(
        id: Long,
        player: Player,
        map: MapInfo,
        difficulty: MapDifficulty,
        accuracy: Double,
        pp: Double,
        daysAgo: Long,
        fullCombo: Boolean,
    ) = Score(
        id = id,
        playerId = player.id,
        leaderboardId = "demo$id",
        map = map,
        difficulty = difficulty,
        accuracy = accuracy,
        pp = pp,
        rank = 1000 + id.toInt(),
        modifiers = emptyList(),
        missedNotes = if (fullCombo) 0 else 3,
        badCuts = 0,
        fullCombo = fullCombo,
        maxCombo = 800,
        baseScore = (accuracy * MAX_SCORE).toInt(),
        modifiedScore = (accuracy * MAX_SCORE).toInt(),
        bombCuts = 0,
        wallsHit = if (fullCombo) 0 else 1,
        pauses = if (fullCombo) 0 else 2,
        postedAt = day0.minusSeconds(daysAgo * SECONDS_IN_DAY),
        hasReplay = true,
    )
}
