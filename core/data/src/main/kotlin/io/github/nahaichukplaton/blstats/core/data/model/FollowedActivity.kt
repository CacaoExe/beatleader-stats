package io.github.nahaichukplaton.blstats.core.data.model

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Score

/** Скор из ленты подписок вместе с его автором. */
data class FollowedScore(
    val score: Score,
    val player: FollowedPlayer,
)

/**
 * Ход обновления ленты или рейтинга подписок.
 *
 * @property loaded сколько игроков уже загружено.
 * @property failed на скольких игроках загрузка не удалась.
 * @property total сколько игроков нужно загрузить; 0, если подписок нет или не получен их список.
 * @property error причина, если не получен список подписок (тогда [total] = 0) или не удалось ни одного запроса.
 */
data class FollowedLoadProgress(
    val loaded: Int,
    val failed: Int,
    val total: Int,
    val error: DataError? = null,
) {
    val isDone: Boolean get() = loaded + failed >= total
}
