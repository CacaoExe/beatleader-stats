package io.github.nahaichukplaton.blstats.core.network.beatleader

import kotlinx.serialization.Serializable

// DTO ответов BeatLeader. Наружу из модуля не выходят.
// Поля — только те, что нужны приложению; всё необязательное имеет значение по умолчанию.

@Serializable
internal data class PagedDto<T>(
    val metadata: PageMetadataDto,
    val data: List<T>,
)

@Serializable
internal data class PageMetadataDto(
    val itemsPerPage: Int,
    val page: Int,
    val total: Int,
)

/** Элемент `/player/{id}/followers`: только ник и аватар, без страны, ранга и PP. */
@Serializable
internal data class FollowerDto(
    val id: String,
    val name: String,
    val avatar: String? = null,
    val mutual: Boolean = false,
)

@Serializable
internal data class PlayerDto(
    val id: String,
    val name: String,
    val avatar: String? = null,
    val country: String? = null,
    val pp: Double = 0.0,
    val rank: Int = 0,
    val countryRank: Int = 0,
    val accPp: Double = 0.0,
    val passPp: Double = 0.0,
    val techPp: Double = 0.0,
    val lastWeekPp: Double = 0.0,
    val lastWeekRank: Int = 0,
    val lastWeekCountryRank: Int = 0,
    val clans: List<ClanDto>? = null,
    val scoreStats: PlayerScoreStatsDto? = null,
    val badges: List<BadgeDto>? = null,
)

@Serializable
internal data class ClanDto(
    val id: Int,
    val tag: String,
    val color: String? = null,
)

@Serializable
internal data class PlayerScoreStatsDto(
    val averageRankedAccuracy: Double = 0.0,
    val topPp: Double = 0.0,
    val totalPlayCount: Int = 0,
    val rankedPlayCount: Int = 0,
)

/**
 * Скор. Данные карты приходят по-разному:
 * - в списке скоров игрока — во вложенном [leaderboard];
 * - в `/score/{id}` — в полях [song] и [difficulty] самого скора;
 * - в `/score/{player}/{hash}/…` — не приходят вовсе.
 */
@Serializable
internal data class ScoreDto(
    val id: Long,
    val playerId: String? = null,
    val leaderboardId: String? = null,
    val baseScore: Int = 0,
    val modifiedScore: Int = 0,
    val accuracy: Double = 0.0,
    val pp: Double = 0.0,
    val rank: Int = 0,
    val modifiers: String? = null,
    val badCuts: Int = 0,
    val missedNotes: Int = 0,
    val bombCuts: Int = 0,
    val wallsHit: Int = 0,
    val pauses: Int = 0,
    val fullCombo: Boolean = false,
    val maxCombo: Int = 0,
    val timepost: Long = 0,
    val replay: String? = null,
    val leaderboard: LeaderboardRefDto? = null,
    val song: SongDto? = null,
    val difficulty: DifficultyDto? = null,
)

@Serializable
internal data class LeaderboardRefDto(
    val id: String? = null,
    val song: SongDto? = null,
    val difficulty: DifficultyDto? = null,
)

@Serializable
internal data class SongDto(
    val hash: String,
    val name: String,
    val subName: String? = null,
    val author: String? = null,
    val mapper: String? = null,
    val coverImage: String? = null,
    val cover: String? = null,
    val bpm: Double = 0.0,
    // Секунды; у части карт дробные (172.94222222222223), поэтому Double.
    val duration: Double = 0.0,
)

@Serializable
internal data class DifficultyDto(
    val value: Int = 0,
    val difficultyName: String? = null,
    val modeName: String? = null,
    val status: Int = 0,
    val stars: Double? = null,
    // Секунды, как у SongDto.duration: бывают дробными.
    val duration: Double = 0.0,
)

@Serializable
internal data class HistoryPointDto(
    val timestamp: Long,
    val playerId: String? = null,
    val pp: Double = 0.0,
    val rank: Int = 0,
    val countryRank: Int = 0,
    val averageRankedAccuracy: Double = 0.0,
)

/** Значок из `badges` профиля. Вложенный `player` (целый профиль на каждый значок) не читаем. */
@Serializable
internal data class BadgeDto(
    val id: Int,
    val description: String? = null,
    val image: String? = null,
    val link: String? = null,
    val hidden: Boolean = false,
    val priority: Int = 0,
    val timeset: Long = 0,
)

/** Элемент `/player/{id}/achievements`. `level` — объект уровня, а не число. */
@Serializable
internal data class AchievementDto(
    val id: Int,
    val achievementDescription: AchievementDescriptionDto? = null,
    val level: AchievementLevelDto? = null,
    val timeset: Long = 0,
)

@Serializable
internal data class AchievementDescriptionDto(
    val name: String? = null,
    val description: String? = null,
    val levels: List<AchievementLevelDto>? = null,
)

@Serializable
internal data class AchievementLevelDto(
    val name: String? = null,
    val image: String? = null,
    val level: Int = 1,
)

/** `/leaderboard/{id}`: без обёртки `metadata`, размер списка в `plays`. */
@Serializable
internal data class LeaderboardDto(
    val id: String,
    val song: SongDto? = null,
    val difficulty: DifficultyDto? = null,
    val plays: Int = 0,
    val scores: List<LeaderboardScoreDto>? = null,
)

/**
 * Скор в лидерборде. `rank` — глобальное место, `responseRank` (не читаем) — номер строки в ответе.
 * `timeset` тут строка, поэтому время берём из `timepost`; `country` на скоре `null`, страна — в `player`.
 */
@Serializable
internal data class LeaderboardScoreDto(
    val id: Long,
    val rank: Int = 0,
    val accuracy: Double = 0.0,
    val pp: Double = 0.0,
    val fullCombo: Boolean = false,
    val missedNotes: Int = 0,
    val badCuts: Int = 0,
    val timepost: Long = 0,
    val player: PlayerDto? = null,
)

/** Клан из `/clans` и `container` ответа `/clan/{tag}`. */
@Serializable
internal data class ClanSummaryDto(
    val id: Int,
    val tag: String,
    val name: String? = null,
    val color: String? = null,
    val icon: String? = null,
    val description: String? = null,
    val rank: Int = 0,
    val pp: Double = 0.0,
    val playersCount: Int = 0,
    val averageAccuracy: Double = 0.0,
    val captureLeaderboardsCount: Int = 0,
    val rankedPoolPercentCaptured: Double = 0.0,
    val averageRank: Double = 0.0,
)

/** Страница в обёртке `/clan/{tag}…`: как [PagedDto], плюс сам клан в [container]. */
@Serializable
internal data class ClanPageDto<T>(
    val metadata: PageMetadataDto,
    val data: List<T> = emptyList(),
    val container: ClanSummaryDto? = null,
)

/** Карта в `/clan/{tag}/maps`: результат клана и карта во вложенном `leaderboard`. */
@Serializable
internal data class ClanMapDto(
    val leaderboardId: String? = null,
    val leaderboard: LeaderboardRefDto? = null,
    val rank: Int = 0,
    val pp: Double = 0.0,
    val averageAccuracy: Double = 0.0,
)

/** Точка `/clan/{id}/history`. Для неизвестного клана приходит одна точка, где [clanId] и все показатели — нули. */
@Serializable
internal data class ClanHistoryPointDto(
    val timestamp: Long? = null,
    val clanId: Int = 0,
    val pp: Double = 0.0,
    val playersCount: Int = 0,
    val captureLeaderboardsCount: Int = 0,
    val globalMapCaptured: Double = 0.0,
)

/** Файл, на который ведёт `/clans/globalmap`. */
@Serializable
internal data class GlobalMapDto(
    val points: List<GlobalMapPointDto> = emptyList(),
    val clans: List<GlobalMapClanDto> = emptyList(),
)

@Serializable
internal data class GlobalMapPointDto(
    val leaderboardId: String? = null,
    val coverImage: String? = null,
    val stars: Double? = null,
    val tie: Boolean = false,
    val clans: List<GlobalMapClanPpDto> = emptyList(),
)

@Serializable
internal data class GlobalMapClanPpDto(
    val id: Int? = null,
    val pp: Double = 0.0,
)

@Serializable
internal data class GlobalMapClanDto(
    val id: Int? = null,
    val tag: String? = null,
    val color: String? = null,
    val x: Double = 0.0,
    val y: Double = 0.0,
)
