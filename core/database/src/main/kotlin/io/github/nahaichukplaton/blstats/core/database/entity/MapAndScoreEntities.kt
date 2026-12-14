package io.github.nahaichukplaton.blstats.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Карта. [hash] всегда в нижнем регистре. */
@Entity(tableName = "maps")
data class MapEntity(
    @PrimaryKey val hash: String,
    val name: String,
    val subName: String,
    val author: String,
    val mapper: String,
    val coverUrl: String?,
    val bpm: Double,
    val durationSeconds: Long,
    val previewUrl: String?,
    val downloadUrl: String?,
)

/**
 * Скор игрока.
 *
 * @property mapHash hash карты в нижнем регистре.
 * @property difficulty числовое значение сложности из API (1, 3, 5, 7, 9).
 * @property modifiers коды модификаторов через запятую.
 * @property postedAt unix-секунды.
 */
@Entity(
    tableName = "scores",
    foreignKeys = [
        ForeignKey(
            entity = MapEntity::class,
            parentColumns = ["hash"],
            childColumns = ["mapHash"],
        ),
    ],
    indices = [
        Index("playerId", "pp"),
        Index("playerId", "postedAt"),
        Index("playerId", "mapHash", "difficulty", "mode"),
        Index("mapHash"),
    ],
)
data class ScoreEntity(
    @PrimaryKey val id: Long,
    val playerId: String,
    val leaderboardId: String,
    val mapHash: String,
    val difficulty: Int,
    val mode: String,
    val stars: Double?,
    val ranked: Boolean,
    val accuracy: Double,
    val pp: Double,
    val rank: Int,
    val modifiers: String,
    val missedNotes: Int,
    val badCuts: Int,
    val fullCombo: Boolean,
    val maxCombo: Int,
    val baseScore: Int,
    val modifiedScore: Int,
    val bombCuts: Int,
    val wallsHit: Int,
    val pauses: Int,
    val postedAt: Long,
    val hasReplay: Boolean,
)

data class ScoreWithMap(
    @Embedded val score: ScoreEntity,
    @Relation(parentColumn = "mapHash", entityColumn = "hash")
    val map: MapEntity,
)

/** Окно превью карты из `Info.dat`. [hash] в нижнем регистре. */
@Entity(tableName = "preview_windows")
data class PreviewWindowEntity(
    @PrimaryKey val hash: String,
    val startMillis: Long,
    val durationMillis: Long,
)
