package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationHistoryRepository
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.time.Instant

/**
 * [NotificationHistoryRepository] в памяти. [record] только запоминает вызов: записи для теста задаются
 * через конструктор или [records].
 */
class FakeNotificationHistoryRepository(
    initial: List<NotificationRecord> = emptyList(),
    seenAt: Instant? = null,
) : NotificationHistoryRepository {
    val records = MutableStateFlow(initial)
    private val seen = MutableStateFlow(seenAt)

    /** Все вызовы [markSeen], по порядку. */
    val seenMarks = mutableListOf<Instant>()

    /** Сколько раз вызвали [clearAll]. */
    var clearCount = 0
        private set

    override fun observe(): Flow<List<NotificationRecord>> = records

    override val hasUnread: Flow<Boolean> = combine(records, seen) { list, seenAt ->
        val latest = list.maxOfOrNull { it.detectedAt }
        latest != null && (seenAt == null || latest > seenAt)
    }

    override suspend fun lastSeenAt(): Instant? = seen.value

    override suspend fun record(alerts: List<NotificationAlert>, detectedAt: Instant) = Unit

    override suspend fun clearAll() {
        clearCount++
        records.update { emptyList() }
    }

    override suspend fun markSeen(now: Instant) {
        seenMarks += now
        seen.value = now
    }
}
