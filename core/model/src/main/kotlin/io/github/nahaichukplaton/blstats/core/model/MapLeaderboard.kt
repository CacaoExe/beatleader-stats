package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Лидерборд одной карты: что за карта и сколько на ней результатов.
 *
 * @property id ID лидерборда BeatLeader (`b72491`), он же `Score.leaderboardId`.
 * @property totalPlays сколько всего результатов на лидерборде. Если список запрошен с фильтром по стране,
 * это число результатов этой страны: API отдаёт в `plays` размер отфильтрованного списка.
 */
data class MapLeaderboard(
    val id: String,
    val map: MapInfo,
    val difficulty: MapDifficulty,
    val totalPlays: Int,
)

/**
 * Строка лидерборда карты.
 *
 * @property rank место на лидерборде (`rank`): глобальное, даже когда список отфильтрован по стране.
 * Позиция в самом отфильтрованном списке в модель не попадает: это номер строки.
 * @property player игрок; поля `Player.stats` и `Player.clans` не заполнены: API их здесь не отдаёт.
 * @property accuracy доля от 0 до 1, не проценты.
 */
data class LeaderboardEntry(
    val scoreId: Long,
    val rank: Int,
    val player: Player,
    val accuracy: Double,
    val pp: Double,
    val fullCombo: Boolean,
    val missedNotes: Int,
    val badCuts: Int,
    val postedAt: Instant,
)
