package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Профиль игрока. [id] — основной ID из ответа API.
 *
 * Показатели из `PlayerStats` лежат в nullable-колонках: они либо заданы все, либо все `null`.
 */
@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarUrl: String?,
    val country: String,
    val pp: Double,
    val rank: Int,
    val countryRank: Int,
    val accPp: Double?,
    val passPp: Double?,
    val techPp: Double?,
    val lastWeekPp: Double?,
    val lastWeekRank: Int?,
    val lastWeekCountryRank: Int?,
    val averageRankedAccuracy: Double?,
    val topPp: Double?,
    val totalPlayCount: Int?,
    val rankedPlayCount: Int?,
)

/** Клан игрока. [position] хранит порядок кланов из ответа API. */
@Entity(
    tableName = "player_clans",
    primaryKeys = ["playerId", "clanId"],
    foreignKeys = [
        ForeignKey(
            entity = PlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["playerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PlayerClanEntity(
    val playerId: String,
    val clanId: Int,
    val tag: String,
    val color: String?,
    val position: Int,
)

/**
 * Соответствие «запрошенный ID → основной ID».
 *
 * На запрос по короткому Oculus ID API отвечает игроком с другим, основным (Steam) ID.
 */
@Entity(
    tableName = "player_aliases",
    foreignKeys = [
        ForeignKey(
            entity = PlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["playerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playerId")],
)
data class PlayerAliasEntity(
    @PrimaryKey val alias: String,
    val playerId: String,
)

data class PlayerWithClans(
    @Embedded val player: PlayerEntity,
    @Relation(parentColumn = "id", entityColumn = "playerId")
    val clans: List<PlayerClanEntity>,
)

/** Точка истории ранга. [timestamp] — unix-секунды. */
@Entity(tableName = "rank_history", primaryKeys = ["playerId", "timestamp"])
data class RankHistoryEntity(
    val playerId: String,
    val timestamp: Long,
    val pp: Double,
    val rank: Int,
    val countryRank: Int,
    val averageRankedAccuracy: Double,
)
