package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.flow.Flow

/**
 * Активность подписок игрока [ownerId]: лента их свежих скоров и рейтинг по PP.
 *
 * Источник правды — база: `observe…` читает кэш, `refresh…` грузит игроков параллельно и пишет каждого
 * в базу сразу после ответа, так что данные появляются постепенно.
 */
interface FollowedActivityRepository {
    /** Лента: до 50 свежих скоров подписок, новые первыми. */
    fun observeScores(ownerId: String): Flow<List<FollowedScore>>

    /** Рейтинг по PP: подписки с загруженными профилями и сам владелец. */
    fun observeRanking(ownerId: String): Flow<List<Player>>

    /**
     * Свежа ли лента [ownerId]: последнее успешное обновление было меньше 10 минут назад.
     * Экран при открытии обновляет только несвежие данные; свайп и «Повторить» обновляют всегда.
     */
    suspend fun isScoresFresh(ownerId: String): Boolean

    /** Свежий ли рейтинг [ownerId], как [isScoresFresh]. */
    suspend fun isRankingFresh(ownerId: String): Boolean

    /** Обновление ленты: эмитит прогресс по мере загрузки, завершается после последнего ответа. */
    fun refreshScores(ownerId: String): Flow<FollowedLoadProgress>

    /** Обновление рейтинга (профили подписок и владельца): прогресс как у [refreshScores]. */
    fun refreshRanking(ownerId: String): Flow<FollowedLoadProgress>
}
