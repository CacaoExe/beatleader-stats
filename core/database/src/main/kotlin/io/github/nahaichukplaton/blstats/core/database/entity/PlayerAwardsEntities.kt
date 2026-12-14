package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Entity

/**
 * Значок игрока. [awardedAt] — unix-секунды, [position] хранит порядок из ответа API.
 *
 * Внешнего ключа на `players` нет: значки сохраняются под тем ID, с которым их запросили,
 * и профиль в базе для этого не нужен.
 */
@Entity(tableName = "player_badges", primaryKeys = ["playerId", "id"])
data class BadgeEntity(
    val playerId: String,
    val id: Int,
    val description: String,
    val imageUrl: String,
    val link: String?,
    val awardedAt: Long,
    val position: Int,
)

/** Достижение игрока: полученный уровень. Ключи и [position] — как у [BadgeEntity]. */
@Entity(tableName = "player_achievements", primaryKeys = ["playerId", "id"])
data class AchievementEntity(
    val playerId: String,
    val id: Int,
    val name: String,
    val description: String,
    val iconUrl: String?,
    val level: Int,
    val maxLevel: Int,
    val levelName: String,
    val awardedAt: Long,
    val position: Int,
)
