package io.github.nahaichukplaton.blstats.core.data.notification

import java.time.Instant

/**
 * Что уведомления уже видели у подписанного игрока.
 *
 * @property lastPostedAt время самого свежего увиденного скора (`timepost`).
 * @property lastScoreId ID этого скора: при равном времени новее скор с большим ID.
 * @property maxPp наибольший PP среди увиденных скоров игрока.
 */
data class PlayerBaseline(
    val lastPostedAt: Instant,
    val lastScoreId: Long,
    val maxPp: Double,
)

/** Хранилище отметок по ID подписанных игроков. */
interface NotificationBaselineStore {
    suspend fun load(): Map<String, PlayerBaseline>

    /**
     * Заменяет все сохранённые отметки, но только если уведомления всё ещё включены: проверка могла идти,
     * пока пользователь их выключал, и тогда её отметки не должны вернуть сброшенное.
     */
    suspend fun save(baselines: Map<String, PlayerBaseline>)
}
