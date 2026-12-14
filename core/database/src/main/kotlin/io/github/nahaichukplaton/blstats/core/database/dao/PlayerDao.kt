package io.github.nahaichukplaton.blstats.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerAliasEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerClanEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerWithClans
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PlayerDao {
    /** Игрок по основному ID или по ID, под которым его запрашивали (см. [PlayerAliasEntity]). */
    @Transaction
    @Query(
        """
        SELECT * FROM players
        WHERE id = :id OR id = (SELECT playerId FROM player_aliases WHERE alias = :id)
        LIMIT 1
        """,
    )
    abstract fun observePlayer(id: String): Flow<PlayerWithClans?>

    /**
     * Сохраняет профиль и целиком заменяет его кланы.
     *
     * @param requestedId ID, по которому профиль запрашивали; если он отличается от основного, запоминается как алиас.
     */
    @Transaction
    open suspend fun upsertPlayer(
        player: PlayerEntity,
        clans: List<PlayerClanEntity>,
        requestedId: String = player.id,
    ) {
        upsert(player)
        deleteClans(player.id)
        insertClans(clans)
        if (requestedId != player.id) {
            upsertAlias(PlayerAliasEntity(alias = requestedId, playerId = player.id))
        }
    }

    @Upsert
    protected abstract suspend fun upsert(player: PlayerEntity)

    @Query("DELETE FROM player_clans WHERE playerId = :playerId")
    protected abstract suspend fun deleteClans(playerId: String)

    @Insert
    protected abstract suspend fun insertClans(clans: List<PlayerClanEntity>)

    @Upsert
    protected abstract suspend fun upsertAlias(alias: PlayerAliasEntity)
}
