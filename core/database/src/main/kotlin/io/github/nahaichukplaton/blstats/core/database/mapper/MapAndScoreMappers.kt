package io.github.nahaichukplaton.blstats.core.database.mapper

import io.github.nahaichukplaton.blstats.core.database.entity.MapEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PreviewWindowEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

fun MapInfo.toEntity(): MapEntity = MapEntity(
    hash = hash.lowercase(),
    name = name,
    subName = subName,
    author = author,
    mapper = mapper,
    coverUrl = coverUrl,
    bpm = bpm,
    durationSeconds = duration.inWholeSeconds,
    previewUrl = previewUrl,
    downloadUrl = downloadUrl,
)

fun MapEntity.toModel(): MapInfo = MapInfo(
    hash = hash,
    name = name,
    subName = subName,
    author = author,
    mapper = mapper,
    coverUrl = coverUrl,
    bpm = bpm,
    duration = durationSeconds.seconds,
    previewUrl = previewUrl,
    downloadUrl = downloadUrl,
)

fun Score.toEntity(): ScoreEntity = ScoreEntity(
    id = id,
    playerId = playerId,
    leaderboardId = leaderboardId,
    mapHash = map.hash.lowercase(),
    difficulty = difficulty.difficulty.apiValue,
    mode = difficulty.mode,
    stars = difficulty.stars,
    ranked = difficulty.ranked,
    accuracy = accuracy,
    pp = pp,
    rank = rank,
    modifiers = modifiers.joinToString(","),
    missedNotes = missedNotes,
    badCuts = badCuts,
    fullCombo = fullCombo,
    maxCombo = maxCombo,
    baseScore = baseScore,
    modifiedScore = modifiedScore,
    bombCuts = bombCuts,
    wallsHit = wallsHit,
    pauses = pauses,
    postedAt = postedAt.epochSecond,
    hasReplay = hasReplay,
)

fun ScoreWithMap.toModel(): Score = Score(
    id = score.id,
    playerId = score.playerId,
    leaderboardId = score.leaderboardId,
    map = map.toModel(),
    difficulty = MapDifficulty(
        difficulty = checkNotNull(Difficulty.fromApiValue(score.difficulty)) {
            "Unknown difficulty ${score.difficulty} in score ${score.id}"
        },
        mode = score.mode,
        stars = score.stars,
        ranked = score.ranked,
    ),
    accuracy = score.accuracy,
    pp = score.pp,
    rank = score.rank,
    modifiers = score.modifiers.split(',').filter { it.isNotEmpty() },
    missedNotes = score.missedNotes,
    badCuts = score.badCuts,
    fullCombo = score.fullCombo,
    maxCombo = score.maxCombo,
    baseScore = score.baseScore,
    modifiedScore = score.modifiedScore,
    bombCuts = score.bombCuts,
    wallsHit = score.wallsHit,
    pauses = score.pauses,
    postedAt = Instant.ofEpochSecond(score.postedAt),
    hasReplay = score.hasReplay,
)

fun PreviewWindow.toEntity(hash: String): PreviewWindowEntity = PreviewWindowEntity(
    hash = hash.lowercase(),
    startMillis = start.inWholeMilliseconds,
    durationMillis = duration.inWholeMilliseconds,
)

fun PreviewWindowEntity.toModel(): PreviewWindow = PreviewWindow(
    start = startMillis.milliseconds,
    duration = durationMillis.milliseconds,
)
