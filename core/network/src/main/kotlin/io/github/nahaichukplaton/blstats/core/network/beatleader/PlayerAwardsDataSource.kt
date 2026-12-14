package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.http.apiCall

/** Значки и достижения игрока в BeatLeader. Возвращает доменные модели, исключений не бросает. */
interface PlayerAwardsDataSource {
    /**
     * Значки игрока, без скрытых: сначала с высоким приоритетом, внутри — свежие.
     * API отдаёт их только внутри профиля, поэтому запрос такой же тяжёлый, как `getPlayer`.
     * `NotFound`, если игрока нет.
     */
    suspend fun getPlayerBadges(playerId: String): DataResult<List<Badge>>

    /** Достижения игрока. У игрока без достижений API отвечает пустым массивом: успех с пустым списком. */
    suspend fun getPlayerAchievements(playerId: String): DataResult<List<Achievement>>
}

internal class RetrofitPlayerAwardsDataSource(private val api: BeatLeaderApi) : PlayerAwardsDataSource {
    override suspend fun getPlayerBadges(playerId: String): DataResult<List<Badge>> =
        apiCall { api.getPlayer(playerId) }.map { it.badges.orEmpty().toBadges() }

    override suspend fun getPlayerAchievements(playerId: String): DataResult<List<Achievement>> =
        apiCall { api.getAchievements(playerId) }.map { list -> list.mapNotNull { it.toModelOrNull() } }
}
