package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.network.Page
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** `difficulty.status` для рейтинговой карты. */
private const val STATUS_RANKED = 3

internal fun <R> PageMetadataDto.toPage(items: List<R>): Page<R> =
    Page(items = items, page = page, itemsPerPage = itemsPerPage, total = total)

internal fun FollowerDto.toModel(): FollowedPlayer =
    FollowedPlayer(id = id, name = name, avatarUrl = avatar, mutual = mutual)

internal fun PlayerDto.toModel(): Player = Player(
    id = id,
    name = name,
    avatarUrl = avatar,
    country = country.orEmpty(),
    pp = pp,
    rank = rank,
    countryRank = countryRank,
    clans = clans.orEmpty().map { Clan(id = it.id, tag = it.tag, color = it.color) },
    stats = scoreStats?.let { stats ->
        PlayerStats(
            accPp = accPp,
            passPp = passPp,
            techPp = techPp,
            lastWeekPp = lastWeekPp,
            lastWeekRank = lastWeekRank,
            lastWeekCountryRank = lastWeekCountryRank,
            averageRankedAccuracy = stats.averageRankedAccuracy,
            topPp = stats.topPp,
            totalPlayCount = stats.totalPlayCount,
            rankedPlayCount = stats.rankedPlayCount,
        )
    },
)

/**
 * История для графика: от старых точек к новым.
 *
 * Для несуществующего игрока API отдаёт 200 и одну «нулевую» точку с `playerId: null` — её отбрасываем.
 * Ключ таблицы истории `(playerId, timestamp)`, поэтому из точек с одним временем остаётся первая.
 */
internal fun List<HistoryPointDto>.toModel(): List<RankHistoryPoint> = this
    .filter { it.playerId != null }
    .sortedBy { it.timestamp }
    .distinctBy { it.timestamp }
    .map {
        RankHistoryPoint(
            timestamp = Instant.ofEpochSecond(it.timestamp),
            pp = it.pp,
            rank = it.rank,
            countryRank = it.countryRank,
            averageRankedAccuracy = it.averageRankedAccuracy,
        )
    }

/**
 * @param fallbackDurationSeconds длительность из сложности: в ответе `/score/{id}` у песни нет ни её, ни bpm.
 */
internal fun SongDto.toModel(fallbackDurationSeconds: Double = 0.0): MapInfo = MapInfo(
    hash = hash,
    name = name,
    subName = subName.orEmpty(),
    author = author.orEmpty(),
    mapper = mapper.orEmpty(),
    coverUrl = coverImage ?: cover,
    bpm = bpm,
    duration = (if (duration > 0) duration else fallbackDurationSeconds).seconds,
)

/** `null`, если сложность или режим не распознаны. */
internal fun DifficultyDto.toModelOrNull(): MapDifficulty? {
    val difficulty = Difficulty.fromApiValue(value) ?: difficultyName?.let(Difficulty::fromApiName)
    return if (difficulty == null || modeName.isNullOrEmpty()) {
        null
    } else {
        MapDifficulty(difficulty = difficulty, mode = modeName, stars = stars, ranked = status == STATUS_RANKED)
    }
}

/** Карта и сложность из ответа; `null`, если карты нет или сложность не распознана. */
internal fun mapWithDifficultyOrNull(song: SongDto?, difficulty: DifficultyDto?): Pair<MapInfo, MapDifficulty>? {
    val map = song?.toModel(fallbackDurationSeconds = difficulty?.duration ?: 0.0)
    val mapDifficulty = difficulty?.toModelOrNull()
    return if (map == null || mapDifficulty == null) null else map to mapDifficulty
}

/**
 * Скор с картой и сложностью из самого ответа: из вложенного `leaderboard` (список скоров)
 * или из полей `song` и `difficulty` (`/score/{id}`).
 *
 * `null`, если в ответе нет карты или сложность не распознана.
 *
 * @param requestedPlayerId ID игрока, если в ответе нет `playerId`.
 */
internal fun ScoreDto.toModelOrNull(requestedPlayerId: String = ""): Score? {
    val (map, mapDifficulty) = mapWithDifficultyOrNull(leaderboard?.song ?: song, leaderboard?.difficulty ?: difficulty)
        ?: return null
    return toModel(requestedPlayerId, map, mapDifficulty)
}

/** Скор с картой и сложностью, известными вызывающему (в ответе `/score/{player}/{hash}/…` их нет). */
internal fun ScoreDto.toModel(requestedPlayerId: String, map: MapInfo, difficulty: MapDifficulty): Score = Score(
    id = id,
    playerId = playerId ?: requestedPlayerId,
    leaderboardId = leaderboardId ?: leaderboard?.id.orEmpty(),
    map = map,
    difficulty = difficulty,
    accuracy = accuracy,
    pp = pp,
    rank = rank,
    modifiers = modifiers.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() },
    missedNotes = missedNotes,
    badCuts = badCuts,
    fullCombo = fullCombo,
    maxCombo = maxCombo,
    baseScore = baseScore,
    modifiedScore = modifiedScore,
    bombCuts = bombCuts,
    wallsHit = wallsHit,
    pauses = pauses,
    // timeset различается между эндпоинтами, timepost одинаков.
    postedAt = Instant.ofEpochSecond(timepost),
    hasReplay = !replay.isNullOrEmpty(),
)
