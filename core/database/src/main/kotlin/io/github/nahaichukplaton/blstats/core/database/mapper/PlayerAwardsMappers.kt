package io.github.nahaichukplaton.blstats.core.database.mapper

import io.github.nahaichukplaton.blstats.core.database.entity.AchievementEntity
import io.github.nahaichukplaton.blstats.core.database.entity.BadgeEntity
import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import java.time.Instant

fun Badge.toEntity(playerId: String, position: Int): BadgeEntity = BadgeEntity(
    playerId = playerId,
    id = id,
    description = description,
    imageUrl = imageUrl,
    link = link,
    awardedAt = awardedAt.epochSecond,
    position = position,
)

fun BadgeEntity.toModel(): Badge = Badge(
    id = id,
    description = description,
    imageUrl = imageUrl,
    link = link,
    awardedAt = Instant.ofEpochSecond(awardedAt),
)

fun Achievement.toEntity(playerId: String, position: Int): AchievementEntity = AchievementEntity(
    playerId = playerId,
    id = id,
    name = name,
    description = description,
    iconUrl = iconUrl,
    level = level,
    maxLevel = maxLevel,
    levelName = levelName,
    awardedAt = awardedAt.epochSecond,
    position = position,
)

fun AchievementEntity.toModel(): Achievement = Achievement(
    id = id,
    name = name,
    description = description,
    iconUrl = iconUrl,
    level = level,
    maxLevel = maxLevel,
    levelName = levelName,
    awardedAt = Instant.ofEpochSecond(awardedAt),
)
