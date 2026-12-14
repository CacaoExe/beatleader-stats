package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/** Значок профиля BeatLeader (за турниры, события, недели рейтинга). Скрытые значки в модель не попадают. */
data class Badge(
    val id: Int,
    val description: String,
    val imageUrl: String,
    val link: String?,
    val awardedAt: Instant,
)

/**
 * Достижение игрока: полученный им уровень достижения.
 *
 * @property name название достижения (одно на все уровни), например `Ranked Week 100`.
 * @property description описание достижения.
 * @property iconUrl картинка полученного уровня (может быть gif).
 * @property level номер полученного уровня, с 1.
 * @property maxLevel наибольший номер уровня у этого достижения; не меньше [level].
 * @property levelName название полученного уровня, например `Poll Participant`.
 */
data class Achievement(
    val id: Int,
    val name: String,
    val description: String,
    val iconUrl: String?,
    val level: Int,
    val maxLevel: Int,
    val levelName: String,
    val awardedAt: Instant,
)

/** Значки и достижения игрока. */
data class PlayerAwards(
    val badges: List<Badge> = emptyList(),
    val achievements: List<Achievement> = emptyList(),
)
