package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap

/** Скоры. Карты скоров должны быть сохранены раньше через [MapDao.upsertMaps]. */
@Dao
interface ScoreDao {
    @Upsert
    suspend fun upsertScores(scores: List<ScoreEntity>)

    @Transaction
    @Query("SELECT * FROM scores WHERE id = :scoreId")
    suspend fun getScore(scoreId: Long): ScoreWithMap?

    /**
     * Самый новый скор игрока на карте (старые версии улучшенного скора остаются в таблице);
     * [mapHash] в нижнем регистре, [difficulty] — числовое значение API.
     */
    @Transaction
    @Query(
        """
        SELECT * FROM scores
        WHERE playerId = :playerId AND mapHash = :mapHash AND difficulty = :difficulty AND mode = :mode
        ORDER BY postedAt DESC, id DESC
        LIMIT 1
        """,
    )
    suspend fun getScoreOnMap(playerId: String, mapHash: String, difficulty: Int, mode: String): ScoreWithMap?

    /** Самый новый закэшированный скор игрока (по времени публикации) или `null`. */
    @Transaction
    @Query("SELECT * FROM scores WHERE playerId = :playerId ORDER BY postedAt DESC, id DESC LIMIT 1")
    suspend fun getLatestScore(playerId: String): ScoreWithMap?

    /** Любой закэшированный скор на этой сложности карты — чтобы узнать её звёзды и статус. */
    @Transaction
    @Query("SELECT * FROM scores WHERE mapHash = :mapHash AND difficulty = :difficulty AND mode = :mode LIMIT 1")
    suspend fun getAnyScoreOnMap(mapHash: String, difficulty: Int, mode: String): ScoreWithMap?
}
