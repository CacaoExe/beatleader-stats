package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Relation

/**
 * Подписка игрока [ownerId] на [playerId].
 *
 * @property position место в списке подписок в порядке сервера, с 0.
 */
@Entity(tableName = "followed_players", primaryKeys = ["ownerId", "playerId"])
data class FollowedPlayerEntity(
    val ownerId: String,
    val playerId: String,
    val position: Int,
    val name: String,
    val avatarUrl: String?,
    val mutual: Boolean,
)

/** Скор из ленты подписок игрока [ownerId]. Сам скор и его карта лежат в `scores` и `maps`. */
@Entity(
    tableName = "followed_scores",
    primaryKeys = ["ownerId", "scoreId"],
    foreignKeys = [
        ForeignKey(
            entity = ScoreEntity::class,
            parentColumns = ["id"],
            childColumns = ["scoreId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("scoreId")],
)
data class FollowedScoreEntity(
    val ownerId: String,
    val scoreId: Long,
)

/** Скор ленты с картой и данными автора из `followed_players`. */
data class FollowedScoreRow(
    @Embedded val score: ScoreEntity,
    @Relation(parentColumn = "mapHash", entityColumn = "hash")
    val map: MapEntity,
    val authorName: String,
    val authorAvatarUrl: String?,
    val authorMutual: Boolean,
)
