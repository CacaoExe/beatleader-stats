package io.github.nahaichukplaton.blstats.core.model

/**
 * Клан в рейтинге кланов. От [Clan] (клан в профиле игрока) отличается статистикой.
 *
 * @property color строка вида `#47ffaf`.
 * @property averageAccuracy доля от 0 до 1, не проценты.
 * @property capturedMapsCount сколько карт клан захватил (`captureLeaderboardsCount`).
 * @property rankedPoolPercentCaptured доля захваченных карт от всех рейтинговых, от 0 до 1.
 */
data class ClanSummary(
    val id: Int,
    val tag: String,
    val name: String,
    val color: String?,
    val iconUrl: String?,
    val rank: Int,
    val pp: Double,
    val playersCount: Int,
    val averageAccuracy: Double,
    val capturedMapsCount: Int,
    val rankedPoolPercentCaptured: Double,
)

/** Клан целиком: статистика и описание. [description] может быть пустым. */
data class ClanDetails(
    val summary: ClanSummary,
    val description: String,
)

/**
 * Карта, захваченная кланом.
 *
 * @property leaderboardId ID лидерборда карты.
 * @property rank место клана на этой карте.
 * @property pp PP клана на карте.
 * @property averageAccuracy средняя точность участников клана на карте, доля от 0 до 1.
 * @property map у карт в списке захваченных нет bpm, поэтому `map.bpm` равен 0.
 */
data class CapturedMap(
    val leaderboardId: String,
    val map: MapInfo,
    val difficulty: MapDifficulty,
    val rank: Int,
    val pp: Double,
    val averageAccuracy: Double,
)
