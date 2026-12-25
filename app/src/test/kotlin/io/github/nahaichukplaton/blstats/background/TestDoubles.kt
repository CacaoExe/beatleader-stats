package io.github.nahaichukplaton.blstats.background

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationHistoryRepository
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationRecord
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.notification.AlertNotifier
import io.github.nahaichukplaton.blstats.widget.InMemoryPreferences
import io.github.nahaichukplaton.blstats.widget.MutableTestClock
import io.github.nahaichukplaton.blstats.widget.WidgetController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class FakeAlertNotifier : AlertNotifier {
    val shown = mutableListOf<Pair<List<NotificationAlert>, Int>>()

    var channelRequests = 0
        private set

    override fun ensureChannels() {
        channelRequests++
    }

    override fun show(alerts: List<NotificationAlert>, overflow: Int) {
        if (alerts.isNotEmpty()) shown += alerts to overflow
    }

    /** Разрешила ли система напоминание. */
    var reminderAllowed = true

    var remindersShown = 0
        private set

    /** Висит ли напоминание в шторке. */
    var reminderVisible = false
        private set

    override fun canShowProfileReminder(): Boolean = reminderAllowed

    override fun showProfileReminder() {
        remindersShown++
        reminderVisible = true
    }

    override fun cancelProfileReminder() {
        reminderVisible = false
    }
}

/** [ProfileReminder] поверх хранилища в памяти; часовой пояс по умолчанию UTC. */
@Suppress("LongParameterList") // Каждый тест подменяет только нужное.
internal fun testProfileReminder(
    myProfile: MyProfileRepository = FakeMyProfileRepository(null),
    notifier: AlertNotifier = FakeAlertNotifier(),
    clock: Clock = MutableTestClock(),
    dataStore: DataStore<Preferences> = InMemoryPreferences(),
    log: BackgroundLog = RecordingBackgroundLog(),
    zone: ZoneId = ZoneOffset.UTC,
) = ProfileReminder(dataStore, myProfile, notifier, log, clock) { zone }

class FakeWidgetController(
    var present: Boolean = false,
    var ids: List<Int>? = null,
    var compareIds: List<Int> = emptyList(),
) : WidgetController {
    var updates = 0
        private set

    /** Выполняется после того, как список виджетов отдан: так тест «привязывает» виджет посреди проверки. */
    var afterWidgetIds: suspend () -> Unit = {}

    /** Если задан, `exists` и `update` бросают его, как сбой хранилища. */
    var existsFailure: Throwable? = null
    var updateFailure: Throwable? = null

    override suspend fun exists(): Boolean {
        existsFailure?.let { throw it }
        return super.exists()
    }

    /** Без явных ID `present` значит один виджет. */
    override suspend fun widgetIds(): List<Int> {
        val result = ids ?: if (present) listOf(1) else emptyList()
        afterWidgetIds()
        return result
    }

    override suspend fun compareWidgetIds(): List<Int> = compareIds

    override suspend fun update() {
        updateFailure?.let { throw it }
        updates++
    }
}

class FakeNotificationHistory : NotificationHistoryRepository {
    val recorded = mutableListOf<Pair<List<NotificationAlert>, Instant>>()

    /** Если задан, `record` бросает его, как сбой базы. */
    var failure: Throwable? = null

    override fun observe(): Flow<List<NotificationRecord>> = flowOf(emptyList())

    override val hasUnread: Flow<Boolean> = flowOf(false)

    override suspend fun record(alerts: List<NotificationAlert>, detectedAt: Instant) {
        failure?.let { throw it }
        recorded += alerts to detectedAt
    }

    override suspend fun clearAll() = Unit

    override suspend fun lastSeenAt(): Instant? = null

    override suspend fun markSeen(now: Instant) = Unit
}

class RecordingBackgroundLog : BackgroundLog {
    val warnings = mutableListOf<Pair<String, Throwable>>()

    override fun warn(message: String, error: Throwable) {
        warnings += message to error
    }
}
