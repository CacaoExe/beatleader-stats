package io.github.nahaichukplaton.blstats.feature.notifications

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationRecord
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import java.time.Instant

internal fun record(
    id: Long,
    detectedAt: Instant,
    type: NotificationType = NotificationType.NewScore,
    mapName: String = "Song $id",
    mineAccuracy: Double? = null,
) = NotificationRecord(
    id = id,
    type = type,
    scoreId = 100 + id,
    playerId = "p$id",
    playerName = "Player $id",
    avatarUrl = null,
    leaderboardId = "lb$id",
    mapName = mapName,
    coverUrl = null,
    difficulty = 9,
    mode = "Standard",
    accuracy = 0.9642,
    pp = 312.4,
    mineAccuracy = mineAccuracy,
    minePp = null,
    scorePostedAt = detectedAt,
    detectedAt = detectedAt,
)
