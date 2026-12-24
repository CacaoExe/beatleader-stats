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

/** От старых точек к новым, без нулевых (ими сервер отвечает, когда истории нет) и без точек, где нет времени. */
internal fun List<ClanHistoryPointDto>.toClanHistory(): List<ClanHistoryPoint> = filterNot { it.isEmpty }
    .mapNotNull { it.toModelOrNull() }
    .sortedBy { it.timestamp }

private fun ClanHistoryPointDto.toModelOrNull(): ClanHistoryPoint? = timestamp?.let {
    ClanHistoryPoint(
        timestamp = Instant.ofEpochSecond(it),
        pp = pp,
        capturedMapsCount = captureLeaderboardsCount,
        rankedPoolPercentCaptured = globalMapCaptured,
    )
}

private val ClanHistoryPointDto.isEmpty: Boolean
    get() = clanId == 0 ||
        (pp == 0.0 && playersCount == 0 && captureLeaderboardsCount == 0 && globalMapCaptured == 0.0)

/** Точки и кланы без ID пропускаются: один плохой элемент не должен прятать всю карту. */
internal fun GlobalMapDto.toModel(): GlobalMap = GlobalMap(
    points = points.mapNotNull { it.toModelOrNull() },
    clans = clans.mapNotNull { it.toModelOrNull() },
)

private fun GlobalMapPointDto.toModelOrNull(): GlobalMapPoint? = leaderboardId?.let { id ->
    GlobalMapPoint(
        leaderboardId = id,
        coverUrl = coverImage?.takeIf(String::isNotEmpty),
        stars = stars,
        isTie = tie,
        clans = clans.mapNotNull { clan -> clan.id?.let { GlobalMapClanPp(clanId = it, pp = clan.pp) } },
    )
}

private fun GlobalMapClanDto.toModelOrNull(): GlobalMapClan? {
    if (id == null || tag == null) return null
    return GlobalMapClan(id = id, tag = tag, color = color, x = x, y = y)
}
