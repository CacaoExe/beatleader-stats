package io.github.nahaichukplaton.blstats.core.model

/** Карта захватов: все рейтинговые карты (около 4 тысяч) и кланы, которые за них борются. */
data class GlobalMap(
    val points: List<GlobalMapPoint>,
    val clans: List<GlobalMapClan>,
)

/**
 * Рейтинговая карта на карте захватов. Своих координат у неё нет.
 *
 * @property leaderboardId ID лидерборда карты.
 * @property isTie первое место делят несколько кланов.
 * @property clans до трёх лучших кланов, первый — владелец карты.
 */
data class GlobalMapPoint(
    val leaderboardId: String,
    val coverUrl: String?,
    val stars: Double?,
    val isTie: Boolean,
    val clans: List<GlobalMapClanPp>,
)

/** PP клана на карте. [clanId] — это [GlobalMapClan.id]. */
data class GlobalMapClanPp(
    val clanId: Int,
    val pp: Double,
)

/**
 * Клан на карте захватов.
 *
 * @property color строка вида `#47ffaf`.
 * @property x координата клана от сервера. У части кланов, в том числе с захваченными картами, [x] и [y] равны 0:
 * места для них сервер не задал.
 */
data class GlobalMapClan(
    val id: Int,
    val tag: String,
    val color: String?,
    val x: Double,
    val y: Double,
)
