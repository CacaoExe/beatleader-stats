package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.database.dao.PlayerDao
import io.github.nahaichukplaton.blstats.core.database.dao.RankHistoryDao
import io.github.nahaichukplaton.blstats.core.database.mapper.toClanEntities
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.database.mapper.toModel
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * [PlayerRepository] поверх Room и BeatLeader: UI читает базу, сеть только обновляет её.
 *
 * История ранга хранится под тем ID, с которым её запросили. Если профиль открыт по короткому
 * Oculus ID, историю нужно запрашивать и наблюдать с одним и тем же ID.
 */
internal class OfflineFirstPlayerRepository @Inject constructor(
    private val network: BeatLeaderDataSource,
    private val playerDao: PlayerDao,
    private val rankHistoryDao: RankHistoryDao,
    private val stamps: CacheStampStore,
    private val log: DataLog,
) : PlayerRepository {
    override suspend fun search(query: String): DataResult<List<Player>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            DataResult.Success(emptyList())
        } else {
            network.searchPlayers(trimmed).map { it.items }
        }
    }

    override suspend fun following(playerId: String): DataResult<List<FollowedPlayer>> =
        network.getFollowing(playerId)

    override suspend fun followers(playerId: String): DataResult<List<FollowedPlayer>> =
        network.getFollowers(playerId)

    override suspend fun topPlayers(country: String?, page: Int): DataResult<PlayerRankingPage> =
        network.getTopPlayers(page = page, count = PlayerRankingPage.PAGE_SIZE, country = country)
            .map { PlayerRankingPage(players = it.items, total = it.total) }

    override fun observePlayer(id: String): Flow<Player?> = playerDao.observePlayer(id).map { it?.toModel() }

    override suspend fun refreshPlayer(id: String, force: Boolean): DataResult<Unit> =
        log.guardStorage("refresh the player") {
            val key = CacheStampStore.playerKey(id)
            if (!force && stamps.isFresh(key) && playerDao.observePlayer(id).first() != null) {
                DataResult.Success(Unit)
            } else {
                network.getPlayer(id).map { player ->
                    // id в ответе может отличаться от запрошенного — тогда запрошенный сохраняется как алиас.
                    playerDao.upsertPlayer(player.toEntity(), player.toClanEntities(), requestedId = id)
                    stamps.stamp(key)
                }
            }
        }

    override fun observeRankHistory(playerId: String): Flow<List<RankHistoryPoint>> =
        rankHistoryDao.observeHistory(playerId).map { points -> points.map { it.toModel() } }

    override suspend fun refreshRankHistory(playerId: String, days: Int): DataResult<Unit> =
        log.guardStorage("store the rank history") {
            network.getRankHistory(playerId, days).map { points ->
                rankHistoryDao.replaceHistory(playerId, points.map { it.toEntity(playerId) })
            }
        }
}
