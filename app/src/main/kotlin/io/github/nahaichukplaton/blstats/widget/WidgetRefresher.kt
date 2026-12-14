package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.background.CheckRequester
import io.github.nahaichukplaton.blstats.background.logFailure
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

/**
 * Решает, что делать с нажатием кнопки обновления: проверку ставим, только если игрока этого виджета не обновляли
 * последние [MIN_REFRESH_INTERVAL] (иначе каждое нажатие било бы по BeatLeader до 10 + 10 запросов).
 * Время обновления лежит на диске ([WidgetConfigStore.refreshedAt]), а не в памяти процесса: действие виджета
 * может прийти в новый процесс. Виджет перерисовывается всегда, чтобы нажатие было заметно.
 */
class WidgetRefresher @Inject constructor(
    private val configs: WidgetConfigStore,
    private val myProfile: MyProfileRepository,
    private val checks: CheckRequester,
    private val clock: Clock,
) {
    suspend fun refresh(widgetId: Int, redraw: suspend () -> Unit) {
        // Сбой чтения или постановки проверки не должен отнимать у нажатия перерисовку.
        logFailure(TAG, "requesting a check") { if (isDue(widgetId)) checks.checkNow() }
        redraw()
    }

    private suspend fun isDue(widgetId: Int): Boolean {
        val playerId = configs.get(widgetId)?.playerId ?: myProfile.myPlayerId.first()
        val refreshedAt = playerId?.let { configs.refreshedAt(it) } ?: return true
        val age = Duration.between(refreshedAt, clock.instant())
        // Время из будущего (сдвинули часы) не должно блокировать проверки.
        return age.isNegative || age >= MIN_REFRESH_INTERVAL
    }

    companion object {
        /** Не чаще одной проверки по кнопке обновления на игрока за этот срок. */
        val MIN_REFRESH_INTERVAL: Duration = Duration.ofSeconds(60)

        private const val TAG = "WidgetRefresher"
    }
}
