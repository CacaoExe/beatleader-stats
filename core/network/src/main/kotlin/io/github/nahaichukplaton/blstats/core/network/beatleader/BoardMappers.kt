package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClan
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClanPp
import io.github.nahaichukplaton.blstats.core.model.GlobalMapPoint
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import java.time.Instant
import kotlin.math.absoluteValue

/** `null`, если в ответе нет карты или сложность не распознана. */
internal fun LeaderboardDto.toModelOrNull(): MapLeaderboard? {
    val (map, mapDifficulty) = mapWithDifficultyOrNull(song, difficulty) ?: return null
    return MapLeaderboard(id = id, map = map, difficulty = mapDifficulty, totalPlays = plays)
}

/** `null`, если в скоре нет игрока. */
internal fun LeaderboardScoreDto.toModelOrNull(): LeaderboardEntry? = player?.let {
    LeaderboardEntry(
        scoreId = id,
        rank = rank,
        player = it.toModel(),
        accuracy = accuracy,
        pp = pp,
        fullCombo = fullCombo,
        missedNotes = missedNotes,
        badCuts = badCuts,
        postedAt = Instant.ofEpochSecond(timepost),
    )
}

internal fun ClanSummaryDto.toModel(): ClanSummary = ClanSummary(
    id = id,
    tag = tag,
    name = name.orEmpty(),
    color = color,
    iconUrl = icon?.takeIf(String::isNotEmpty),
    rank = rank,
    pp = pp,
    playersCount = playersCount,
    averageAccuracy = averageAccuracy,
    capturedMapsCount = captureLeaderboardsCount,
    rankedPoolPercentCaptured = rankedPoolPercentCaptured,
    averageRank = averageRank,
)

/** `null`, если в элементе нет карты или сложность не распознана. */
internal fun ClanMapDto.toModelOrNull(sort: ClanMapSort): ClanMap? {
    val mapWithDifficulty = mapWithDifficultyOrNull(leaderboard?.song, leaderboard?.difficulty)
    val id = leaderboardId ?: leaderboard?.id
    if (mapWithDifficulty == null || id == null) return null
    return ClanMap(
        leaderboardId = id,
        map = mapWithDifficulty.first,
        difficulty = mapWithDifficulty.second,
        rank = rank,
        pp = clanMapPp(pp, sort),
        averageAccuracy = averageAccuracy,
    )
}

/** Поле `pp` сервер заполняет по-разному в зависимости от сортировки; отставание приходит отрицательным. */
private fun clanMapPp(pp: Double, sort: ClanMapSort): ClanMapPp = when (sort) {
    ClanMapSort.CapturedFirst -> ClanMapPp.Total(pp)
    ClanMapSort.EasiestToLose -> ClanMapPp.Lead(pp.absoluteValue)
    ClanMapSort.EasiestToCapture -> ClanMapPp.Deficit(pp.absoluteValue)
}

/** От старых точек к новым, без нулевых: ими сервер отвечает, когда истории нет. */
internal fun List<ClanHistoryPointDto>.toClanHistory(): List<ClanHistoryPoint> = filterNot { it.isEmpty }
    .sortedBy { it.timestamp }
    .map {
        ClanHistoryPoint(
            timestamp = Instant.ofEpochSecond(it.timestamp),
            pp = it.pp,
            capturedMapsCount = it.captureLeaderboardsCount,
            rankedPoolPercentCaptured = it.globalMapCaptured,
        )
    }

private val ClanHistoryPointDto.isEmpty: Boolean
    get() = clanId == 0 ||
        (pp == 0.0 && playersCount == 0 && captureLeaderboardsCount == 0 && globalMapCaptured == 0.0)

internal fun GlobalMapDto.toModel(): GlobalMap = GlobalMap(
    points = points.map { point ->
        GlobalMapPoint(
            leaderboardId = point.leaderboardId,
            coverUrl = point.coverImage?.takeIf(String::isNotEmpty),
            stars = point.stars,
            isTie = point.tie,
            clans = point.clans.map { GlobalMapClanPp(clanId = it.id, pp = it.pp) },
        )
    },
    clans = clans.map { GlobalMapClan(id = it.id, tag = it.tag, color = it.color, x = it.x, y = it.y) },
)
