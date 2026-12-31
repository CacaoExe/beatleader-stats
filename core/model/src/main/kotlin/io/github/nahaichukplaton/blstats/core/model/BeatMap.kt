package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Карта из списка карт BeatLeader: песня и все её сложности. Одна сложность с лидербордом — это [MapLeaderboard].
 *
 * @property id ID карты BeatLeader. Обычно это ключ BeatSaver (`56c93`), у перезалитых карт — с `x` на конце,
 * у карт из игры — имя (`BeatSaber`).
 * @property info у карт из списка `previewUrl` и `downloadUrl` не заполнены.
 * @property difficulties сначала режим `Standard`, затем остальные режимы по имени; внутри режима — от простых
 * к сложным. Может быть пустым, если ни одна сложность не распознана.
 */
data class BeatMap(
    val id: String,
    val info: MapInfo,
    val uploadedAt: Instant,
    val difficulties: List<BeatMapDifficulty>,
)

/**
 * Сложность карты вместе с её лидербордом.
 *
 * @property leaderboardId ID лидерборда, он же [MapLeaderboard.id].
 * @property attempts сколько раз сложность пытались пройти, за всё время.
 */
data class BeatMapDifficulty(
    val leaderboardId: String,
    val difficulty: MapDifficulty,
    val attempts: Int,
)
