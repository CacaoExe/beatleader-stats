package io.github.nahaichukplaton.blstats.core.model

/**
 * Клан в рейтинге кланов. От [Clan] (клан в профиле игрока) отличается статистикой.
 *
 * @property color строка вида `#47ffaf`.
 * @property averageAccuracy доля от 0 до 1, не проценты.
 * @property capturedMapsCount сколько карт клан захватил (`captureLeaderboardsCount`).
 * @property rankedPoolPercentCaptured доля захваченных карт от всех рейтинговых, от 0 до 1.
 * @property averageRank среднее место игроков клана в мировом рейтинге, дробное.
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
    val averageRank: Double,
)

/** Клан целиком: статистика и описание. [description] может быть пустым. */
data class ClanDetails(
    val summary: ClanSummary,
    val description: String,
)

/**
 * Карта, на которой у клана есть скоры. Захвачена она кланом или нет, говорит [isCaptured].
 *
 * @property leaderboardId ID лидерборда карты.
 * @property rank место клана на этой карте.
 * @property pp PP клана на карте либо запас или отставание, см. [ClanMapPp].
 * @property averageAccuracy средняя точность участников клана на карте, доля от 0 до 1.
 * @property map у карт клана нет bpm, поэтому `map.bpm` равен 0.
 */
data class ClanMap(
    val leaderboardId: String,
    val map: MapInfo,
    val difficulty: MapDifficulty,
    val rank: Int,
    val pp: ClanMapPp,
    val averageAccuracy: Double,
) {
    /** Клан захватил карту: он на ней первый. */
    val isCaptured: Boolean get() = rank == 1
}

/**
 * Число PP у [ClanMap]. Смысл зависит от сортировки списка: сервер кладёт в одно поле разные величины,
 * поэтому они различаются типом. Запас и отставание хранятся без знака.
 */
sealed interface ClanMapPp {
    val value: Double

    /** PP клана на карте ([ClanMapSort.CapturedFirst]). */
    data class Total(override val value: Double) : ClanMapPp

    /** Насколько клан впереди второго места ([ClanMapSort.EasiestToLose]). */
    data class Lead(override val value: Double) : ClanMapPp

    /** Сколько клану не хватает до первого места ([ClanMapSort.EasiestToCapture]). */
    data class Deficit(override val value: Double) : ClanMapPp
}
