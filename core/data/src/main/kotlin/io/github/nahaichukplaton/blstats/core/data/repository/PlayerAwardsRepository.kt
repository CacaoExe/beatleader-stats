package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.dao.PlayerAwardsDao
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards
import io.github.nahaichukplaton.blstats.core.network.beatleader.PlayerAwardsDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/**
 * Значки и достижения игрока.
 *
 * Источник правды — база: `observeAwards` читает кэш (работает офлайн), `refreshAwards` ходит в сеть и обновляет его.
 * Данные хранятся под тем ID, с которым их запросили: наблюдать и обновлять нужно с одним и тем же ID
 * (как и историю ранга в [PlayerRepository]).
 */
interface PlayerAwardsRepository {
    /** Значки и достижения из кэша; пусты, пока игрок ни разу не загружен. */
    fun observeAwards(playerId: String): Flow<PlayerAwards>

    /**
     * Загружает значки и достижения в кэш одним целым: если любой из двух запросов не удался,
     * кэш остаётся прежним. API отдаёт значки только внутри профиля, поэтому на обновление
     * уходит два запроса, один из них тяжёлый (весь профиль).
     */
    suspend fun refreshAwards(playerId: String): DataResult<Unit>
}

internal class OfflineFirstPlayerAwardsRepository @Inject constructor(
    private val network: PlayerAwardsDataSource,
    private val dao: PlayerAwardsDao,
    private val log: DataLog,
) : PlayerAwardsRepository {
    override fun observeAwards(playerId: String): Flow<PlayerAwards> = combine(
        dao.observeBadges(playerId),
        dao.observeAchievements(playerId),
    ) { badges, achievements ->
        PlayerAwards(badges = badges.map { it.toModel() }, achievements = achievements.map { it.toModel() })
    }

    override suspend fun refreshAwards(playerId: String): DataResult<Unit> =
        when (val badges = network.getPlayerBadges(playerId)) {
            is DataResult.Failure -> badges
            is DataResult.Success -> when (val achievements = network.getPlayerAchievements(playerId)) {
                is DataResult.Failure -> achievements
                is DataResult.Success -> log.guardStorage("store the awards") {
                    dao.replaceAwards(
                        playerId = playerId,
                        badges = badges.data.distinctBy { it.id }
                            .mapIndexed { index, badge -> badge.toEntity(playerId, index) },
                        achievements = achievements.data.distinctBy { it.id }
                            .mapIndexed { index, item -> item.toEntity(playerId, index) },
                    )
                    DataResult.Success(Unit)
                }
            }
        }
}
