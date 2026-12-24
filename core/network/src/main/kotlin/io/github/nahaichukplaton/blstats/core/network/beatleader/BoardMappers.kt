package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import java.time.Instant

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
internal fun ClanMapDto.toModelOrNull(): ClanMap? {
    val mapWithDifficulty = mapWithDifficultyOrNull(leaderboard?.song, leaderboard?.difficulty)
    val id = leaderboardId ?: leaderboard?.id
    if (mapWithDifficulty == null || id == null) return null
    return ClanMap(
        leaderboardId = id,
        map = mapWithDifficulty.first,
        difficulty = mapWithDifficulty.second,
        rank = rank,
        pp = ClanMapPp.Total(pp),
        averageAccuracy = averageAccuracy,
    )
}
