package io.github.nahaichukplaton.blstats.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

internal fun inMemoryDatabase(): BlStatsDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BlStatsDatabase::class.java)
        .allowMainThreadQueries()
        .build()

internal fun testPlayer(
    id: String = "76561190000000001",
    clans: List<Clan> = listOf(Clan(1, "UKR", "#ffdd00"), Clan(2, "BSUA", null)),
    stats: PlayerStats? = testStats(),
) = Player(
    id = id,
    name = "Player $id",
    avatarUrl = "https://example.com/$id.png",
    country = "UA",
    pp = 8952.285,
    rank = 8960,
    countryRank = 41,
    clans = clans,
    stats = stats,
)

internal fun testStats() = PlayerStats(
    accPp = 7116.783,
    passPp = 934.324,
    techPp = 901.184,
    lastWeekPp = 8932.887,
    lastWeekRank = 8974,
    lastWeekCountryRank = 41,
    averageRankedAccuracy = 0.8344,
    topPp = 356.37,
    totalPlayCount = 148,
    rankedPlayCount = 135,
)

internal fun testHistoryPoint(day: Long, rank: Int = 9000) = RankHistoryPoint(
    timestamp = Instant.ofEpochSecond(1_794_000_000 + day * 86_400),
    pp = 8000.0 + day,
    rank = rank,
    countryRank = 40,
    averageRankedAccuracy = 0.83,
)

internal fun testMap(
    hash: String = "1111111111111111111111111111111111111111",
    previewUrl: String? = null,
    downloadUrl: String? = null,
) = MapInfo(
    hash = hash,
    name = "Song $hash",
    subName = "sub",
    author = "Author",
    mapper = "Mapper",
    coverUrl = "https://example.com/$hash.jpg",
    bpm = 126.5,
    duration = 194.seconds,
    previewUrl = previewUrl,
    downloadUrl = downloadUrl,
)

@Suppress("LongParameterList")
internal fun testScore(
    id: Long,
    playerId: String = "76561190000000001",
    map: MapInfo = testMap(),
    difficulty: Difficulty = Difficulty.ExpertPlus,
    pp: Double = 300.0,
    postedAtDay: Long = 0,
    modifiers: List<String> = listOf("PM", "NF"),
) = Score(
    id = id,
    playerId = playerId,
    leaderboardId = "lb$id",
    map = map,
    difficulty = MapDifficulty(difficulty, mode = "Standard", stars = 9.88, ranked = true),
    accuracy = 0.8797331,
    pp = pp,
    rank = 1218,
    modifiers = modifiers,
    missedNotes = 10,
    badCuts = 8,
    fullCombo = false,
    maxCombo = 310,
    baseScore = 1_193_899,
    modifiedScore = 1_200_001,
    bombCuts = 2,
    wallsHit = 3,
    pauses = 4,
    postedAt = Instant.ofEpochSecond(1_792_000_000 + postedAtDay * 86_400),
    hasReplay = true,
)
