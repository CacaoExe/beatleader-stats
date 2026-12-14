package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Игрок BeatLeader.
 *
 * @property id строковый ID (Steam ID или короткий Oculus ID), см. docs/api-notes.md.
 * @property stats подробная статистика; `null`, пока профиль не загружен целиком.
 */
data class Player(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val country: String,
    val pp: Double,
    val rank: Int,
    val countryRank: Int,
    val clans: List<Clan> = emptyList(),
    val stats: PlayerStats? = null,
)

/**
 * Игрок из списка подписок другого игрока. API отдаёт о нём только ник и аватар: страны, ранга и PP нет.
 *
 * @property mutual подписка взаимная.
 */
data class FollowedPlayer(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val mutual: Boolean,
)

/** Клан игрока. [color] — строка вида `#ffdd00`. */
data class Clan(
    val id: Int,
    val tag: String,
    val color: String?,
)

/** Показатели профиля. Точности — доли от 0 до 1, не проценты. */
data class PlayerStats(
    val accPp: Double,
    val passPp: Double,
    val techPp: Double,
    val lastWeekPp: Double,
    val lastWeekRank: Int,
    val lastWeekCountryRank: Int,
    val averageRankedAccuracy: Double,
    val topPp: Double,
    val totalPlayCount: Int,
    val rankedPlayCount: Int,
)

/** Точка истории ранга: одно значение на сутки. */
data class RankHistoryPoint(
    val timestamp: Instant,
    val pp: Double,
    val rank: Int,
    val countryRank: Int,
    val averageRankedAccuracy: Double,
)
