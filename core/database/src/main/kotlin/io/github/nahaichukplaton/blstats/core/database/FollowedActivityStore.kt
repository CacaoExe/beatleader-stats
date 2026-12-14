package io.github.nahaichukplaton.blstats.core.database

import androidx.room.withTransaction
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedPlayerEntity
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedScoreEntity
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedScoreRow
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerWithClans
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Score
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Кэш активности подписок: список подписок игрока и его лента скоров.
 *
 * Скоры и карты лежат в общих `scores`/`maps`, лента хранит только ссылки на них.
 */
class FollowedActivityStore @Inject constructor(
    private val database: BlStatsDatabase,
) {
    private val dao = database.followedActivityDao()
    private val mapDao = database.mapDao()
    private val scoreDao = database.scoreDao()

    /** Последние [FEED_LIMIT] скоров подписок [ownerId], новые первыми. */
    fun observeScores(ownerId: String): Flow<List<FollowedScoreRow>> = dao.observeScores(ownerId, FEED_LIMIT)

    /** Подписки [ownerId] и он сам по убыванию PP; только те, чьи профили уже загружены. */
    fun observeRanking(ownerId: String): Flow<List<PlayerWithClans>> = dao.observeRanking(ownerId)

    /**
     * Заменяет подписки [ownerId]; у тех, на кого он больше не подписан, пропадают и скоры из ленты.
     *
     * Список идёт в `NOT IN (...)`, а у SQLite ограничено число параметров запроса, поэтому длина списка
     * ограничена [MAX_FOLLOWING]: больше подписок вызывающий должен отрезать до записи.
     */
    suspend fun replaceFollowing(ownerId: String, following: List<FollowedPlayer>) = database.withTransaction {
        require(following.size <= MAX_FOLLOWING) {
            "Followed list of ${following.size} exceeds the limit of $MAX_FOLLOWING"
        }
        val ids = following.map { it.id }
        dao.deleteFeedExcept(ownerId, ids)
        dao.deleteFollowedExcept(ownerId, ids)
        dao.upsertFollowed(
            following.mapIndexed { index, player ->
                FollowedPlayerEntity(
                    ownerId = ownerId,
                    playerId = player.id,
                    position = index,
                    name = player.name,
                    avatarUrl = player.avatarUrl,
                    mutual = player.mutual,
                )
            },
        )
    }

    /** Заменяет скоры игрока [playerId] в ленте [ownerId] одной транзакцией. */
    suspend fun replaceFeedOf(ownerId: String, playerId: String, scores: List<Score>) = database.withTransaction {
        dao.deleteFeedOf(ownerId, playerId)
        mapDao.upsertMaps(scores.map { it.map.toEntity() }.distinctBy { it.hash })
        scoreDao.upsertScores(scores.map { it.toEntity() })
        dao.insertFeed(scores.map { FollowedScoreEntity(ownerId, it.id) })
    }

    companion object {
        const val FEED_LIMIT = 50

        /**
         * Больше подписок в базу не пишется. Совпадает с `BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT`
         * (модуль базы не видит сети, равенство проверяет тест в `:core:data`).
         */
        const val MAX_FOLLOWING = 100
    }
}
