package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedPlayerEntity
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedScoreEntity
import io.github.nahaichukplaton.blstats.core.database.entity.FollowedScoreRow
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerWithClans
import kotlinx.coroutines.flow.Flow

/** Лента и рейтинг подписок. Запись идёт через `FollowedActivityStore`, который делает её транзакциями. */
@Dao
interface FollowedActivityDao {
    /** Свежие скоры подписок [ownerId], не больше [limit]; новые первыми. */
    @Transaction
    @Query(
        """
        SELECT scores.*, followed_players.name AS authorName, followed_players.avatarUrl AS authorAvatarUrl,
               followed_players.mutual AS authorMutual
        FROM followed_scores
        JOIN scores ON scores.id = followed_scores.scoreId
        JOIN followed_players ON followed_players.ownerId = followed_scores.ownerId
            AND followed_players.playerId = scores.playerId
        WHERE followed_scores.ownerId = :ownerId
        ORDER BY scores.postedAt DESC, scores.id DESC
        LIMIT :limit
        """,
    )
    fun observeScores(ownerId: String, limit: Int): Flow<List<FollowedScoreRow>>

    /** Подписки [ownerId] и он сам, у которых есть профиль в кэше; по убыванию PP. */
    @Transaction
    @Query(
        """
        SELECT * FROM players
        WHERE id = :ownerId
            OR id = (SELECT playerId FROM player_aliases WHERE alias = :ownerId)
            OR id IN (SELECT playerId FROM followed_players WHERE ownerId = :ownerId)
        ORDER BY pp DESC, id ASC
        """,
    )
    fun observeRanking(ownerId: String): Flow<List<PlayerWithClans>>

    @Upsert
    suspend fun upsertFollowed(players: List<FollowedPlayerEntity>)

    /**
     * Удаляет подписки, которых нет в [keep]. Размер [keep] ограничен лимитом подписок
     * (`FollowedActivityStore.MAX_FOLLOWING`, 100): у SQLite конечное число параметров запроса.
     */
    @Query("DELETE FROM followed_players WHERE ownerId = :ownerId AND playerId NOT IN (:keep)")
    suspend fun deleteFollowedExcept(ownerId: String, keep: List<String>)

    /** Удаляет из ленты скоры игроков, которых нет в [keep]; размер [keep] ограничен так же, как выше. */
    @Query(
        """
        DELETE FROM followed_scores WHERE ownerId = :ownerId
        AND scoreId IN (SELECT id FROM scores WHERE playerId NOT IN (:keep))
        """,
    )
    suspend fun deleteFeedExcept(ownerId: String, keep: List<String>)

    /** Удаляет из ленты [ownerId] скоры игрока [playerId]. */
    @Query(
        """
        DELETE FROM followed_scores WHERE ownerId = :ownerId
        AND scoreId IN (SELECT id FROM scores WHERE playerId = :playerId)
        """,
    )
    suspend fun deleteFeedOf(ownerId: String, playerId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFeed(entries: List<FollowedScoreEntity>)
}
