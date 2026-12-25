package io.github.nahaichukplaton.blstats.background

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.notification.AlertNotifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Напоминание закрепить профиль: уведомления включены, но без профиля их не от кого ждать. Первое приходит через
 * сутки после того, как проверка увидела, что профиля нет, дальше не чаще раза в сутки и не больше [MAX_REMINDERS]
 * подряд, только с [FROM_HOUR] до [TO_HOUR] часов по местному времени.
 *
 * Счёт сбрасывает только закреплённый профиль. Выключенные уведомления убирают напоминание и начинают ожидание суток
 * заново, но счёт сохраняют: иначе переключатель обходил бы предел.
 *
 * Сбой хранилища только пишется в лог и напоминание не показывает: без отметки оно повторялось бы каждый час.
 */
@Singleton
class ProfileReminder internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val myProfile: MyProfileRepository,
    private val notifier: AlertNotifier,
    private val log: BackgroundLog,
    private val clock: Clock,
    private val zone: () -> ZoneId,
) {
    @Inject
    constructor(
        dataStore: DataStore<Preferences>,
        myProfile: MyProfileRepository,
        notifier: AlertNotifier,
        log: BackgroundLog,
        clock: Clock,
    ) : this(dataStore, myProfile, notifier, log, clock, { ZoneId.systemDefault() })

    /** Закрепление профиля посреди проверки ждёт её конца и убирает то, что она успела показать. */
    private val lock = Mutex()

    /** Шаг фоновой проверки. [notificationsActive]: включён хотя бы один вид уведомлений. */
    suspend fun check(notificationsActive: Boolean) = guarded("Could not check the profile reminder") {
        when {
            myProfile.myPlayerId.first() != null -> clear()
            notificationsActive -> remindIfDue()
            else -> stopWaiting()
        }
    }

    /** Профиль закреплён: убирает напоминание из шторки и обнуляет счёт. */
    suspend fun reset() = guarded("Could not reset the profile reminder") { clear() }

    /** Уведомления выключены: убирает напоминание, сутки до следующего пойдут заново после включения. */
    suspend fun pause() = guarded("Could not pause the profile reminder") { stopWaiting() }

    private suspend fun stopWaiting() {
        notifier.cancelProfileReminder()
        dataStore.edit { it.remove(WaitSinceKey) }
    }

    private suspend fun clear() {
        // Сначала шторка: она не должна зависеть от сбоя записи.
        notifier.cancelProfileReminder()
        dataStore.edit {
            it.remove(WaitSinceKey)
            it.remove(CountKey)
        }
    }

    private suspend fun remindIfDue() {
        val now = clock.instant()
        val saved = dataStore.data.first()
        val waitSince = saved[WaitSinceKey]?.let(Instant::ofEpochMilli)
        val count = saved[CountKey] ?: 0
        // Отметка из будущего: часы перевели назад, ждать до неё можно было бы сколько угодно.
        if (waitSince == null || waitSince > now) {
            mark(now, count)
        } else if (isDue(now, waitSince, count) && notifier.canShowProfileReminder()) {
            // Отметка до показа: если она не сохранится, напоминания не будет.
            mark(now, count + 1)
            notifier.showProfileReminder()
        }
    }

    private fun isDue(now: Instant, waitSince: Instant, count: Int): Boolean =
        count < MAX_REMINDERS &&
            Duration.between(waitSince, now) >= INTERVAL &&
            now.atZone(zone()).hour in FROM_HOUR until TO_HOUR

    private suspend fun mark(at: Instant, count: Int) {
        dataStore.edit {
            it[WaitSinceKey] = at.toEpochMilli()
            it[CountKey] = count
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun guarded(failure: String, block: suspend () -> Unit) {
        try {
            lock.withLock { block() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warn(failure, e)
        }
    }

    private companion object {
        const val MAX_REMINDERS = 3
        const val FROM_HOUR = 10
        const val TO_HOUR = 20
        val INTERVAL: Duration = Duration.ofDays(1)

        /** Когда проверка впервые увидела, что профиля нет, или показала последнее напоминание. */
        val WaitSinceKey = longPreferencesKey("profile_reminder_wait_since")
        val CountKey = intPreferencesKey("profile_reminder_count")
    }
}
