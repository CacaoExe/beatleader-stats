package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Скор игрока на карте.
 *
 * @property accuracy доля от 0 до 1, не проценты.
 * @property pp `0` у скоров на нерейтинговых картах.
 * @property baseScore очки без учёта модификаторов.
 * @property modifiedScore очки с учётом модификаторов; по ним считается [accuracy].
 * @property modifiers коды модификаторов (`"PM"`, `"NF"`), пустой список — без модификаторов.
 * @property postedAt время из `timepost`; `timeset` различается между эндпоинтами.
 * @property hasReplay `false`, если у скора нет реплея (кнопку реплея скрываем).
 */
data class Score(
    val id: Long,
    val playerId: String,
    val leaderboardId: String,
    val map: MapInfo,
    val difficulty: MapDifficulty,
    val accuracy: Double,
    val pp: Double,
    val rank: Int,
    val modifiers: List<String>,
    val missedNotes: Int,
    val badCuts: Int,
    val fullCombo: Boolean,
    val maxCombo: Int,
    val baseScore: Int,
    val modifiedScore: Int,
    val bombCuts: Int,
    val wallsHit: Int,
    val pauses: Int,
    val postedAt: Instant,
    val hasReplay: Boolean,
) {
    val key: LeaderboardKey get() = LeaderboardKey(map.hash, difficulty.difficulty, difficulty.mode)

    /**
     * Все ошибки: промахи, плохие разрезы, попадания в бомбы и удары о стены.
     * Так считает сортировка `mistakes` у BeatLeader.
     */
    val mistakes: Int get() = missedNotes + badCuts + bombCuts + wallsHit
}

/**
 * Сортировка списка скоров. Направление у каждой значения фиксированное.
 *
 * Имена [Top] и [Recent] не менять: под ними в базе лежат списки.
 */
enum class ScoreSort {
    /** `sortBy=pp&order=desc` */
    Top,

    /** `sortBy=date&order=desc` */
    Recent,

    /** `sortBy=acc&order=desc` */
    Accuracy,

    /** `sortBy=stars&order=desc` */
    Stars,

    /** `sortBy=rank&order=asc` */
    Rank,

    /** `sortBy=mistakes&order=desc` */
    Mistakes,

    /** `sortBy=pauses&order=desc` */
    Pauses,
}
