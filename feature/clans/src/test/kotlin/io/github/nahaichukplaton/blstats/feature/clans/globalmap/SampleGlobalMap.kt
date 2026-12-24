package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClan
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClanPp
import io.github.nahaichukplaton.blstats.core.model.GlobalMapPoint

private const val UnknownClan = 999

/** Карты захватов для тестов. */
internal object SampleGlobalMap {
    val luck = GlobalMapClan(id = 461, tag = "LUCK", color = "#47ffaf", x = 1030.0, y = 782.0)
    val genx = GlobalMapClan(id = 85, tag = "GENX", color = "#45adde", x = -1015.0, y = 427.0)
    val crab = GlobalMapClan(id = 284, tag = "CRAB", color = "#da1b1b", x = 774.0, y = 1893.0)

    /** Координат сервер не задал, хотя карты у кланов есть. */
    val catt = GlobalMapClan(id = 57340, tag = "CATT", color = "#0400ff", x = 0.0, y = 0.0)
    val nfl = GlobalMapClan(id = 58247, tag = "NFL", color = "#7400d4", x = 0.0, y = 0.0)

    /** Клан без единой карты и далеко от остальных. */
    val gp = GlobalMapClan(id = 295, tag = "GP", color = "#00fbff", x = 510.0, y = 35480.0)

    fun point(id: String, owner: Int?, stars: Double? = 7.0, isTie: Boolean = false, lead: Double = 10.0) =
        GlobalMapPoint(
            leaderboardId = id,
            coverUrl = null,
            stars = stars,
            isTie = isTie,
            clans = if (owner == null) {
                emptyList()
            } else {
                listOf(GlobalMapClanPp(owner, 1000.0 + lead), GlobalMapClanPp(UnknownClan, 1000.0))
            },
        )

    private fun owned(clan: GlobalMapClan, count: Int): List<GlobalMapPoint> =
        List(count) { point(id = "${clan.tag}-$it", owner = clan.id, stars = 2.0 + it % 13, lead = it.toDouble()) }

    /** Размер и пропорции как у настоящей карты: 3987 точек. */
    val full = GlobalMap(
        points = owned(luck, 2300) + owned(genx, 1200) + owned(catt, 207) + owned(crab, 163) + owned(nfl, 117),
        clans = listOf(gp, nfl, crab, catt, genx, luck),
    )

    /** По одной карте у двух кланов: у каждого точка ровно в центре участка. */
    val tiny = GlobalMap(
        points = listOf(point("luck-map", luck.id), point("genx-map", genx.id)),
        clans = listOf(luck, genx, gp),
    )
}
