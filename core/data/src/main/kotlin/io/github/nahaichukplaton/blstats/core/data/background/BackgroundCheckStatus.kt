package io.github.nahaichukplaton.blstats.core.data.background

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Когда фоновая проверка (`CheckWorker`) выполнялась в последний раз; реализация живёт в `:app` рядом с воркером.
 * Настройки показывают это время: если оно давнее, система откладывает работу (экономия батареи).
 */
interface BackgroundCheckStatus {
    /** Время завершения последней проверки, удачной или нет; `null`, пока проверок не было. */
    val lastCheckAt: Flow<Instant?>
}
