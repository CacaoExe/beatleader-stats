package io.github.nahaichukplaton.blstats.background

import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.notification.AlertNotifier
import io.github.nahaichukplaton.blstats.widget.WidgetController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ставит и снимает периодическую проверку [CheckWorker]: раз в час, только при сети, одна на приложение
 * (`UPDATE`: повторный вызов сохраняет отсчёт, но применяет новые период и условия).
 */
@Singleton
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
class WorkScheduler @Inject constructor(
    private val workManager: WorkManager,
    private val widget: WidgetController,
    private val notificationSettings: NotificationSettingsRepository,
    private val myProfile: MyProfileRepository,
    private val pinned: PinnedComparisonRepository,
    private val theme: ThemeRepository,
    private val notifier: AlertNotifier,
    private val profileReminder: ProfileReminder,
    @BackgroundDispatcher dispatcher: CoroutineDispatcher,
) : CheckRequester {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val nowLock = Mutex()

    /**
     * Сверяет расписание сейчас и после каждой смены того, включены ли уведомления хоть какого-то вида,
     * а виджет перерисовывает при смене моего профиля и темы (иначе он показывал бы старое до часа).
     */
    fun startSyncing() {
        subscribe(notificationSettings.settings.map { it.hasActiveTypes }) { active ->
            // Каналы создаём только когда уведомления нужны: на Android 13+ это связано с запросом разрешения.
            if (active) {
                logFailure(TAG, "creating the channels") { notifier.ensureChannels() }
            } else {
                // Без виджета проверки сейчас снимутся, и убрать напоминание будет некому.
                profileReminder.pause()
            }
            sync()
        }
        // Первое значение — то, что виджет уже показывает; перерисовываем только изменения.
        subscribe(myProfile.myPlayerId, skipFirst = true) { myId ->
            if (myId != null) profileReminder.reset()
            logFailure(TAG, "redrawing the widgets") { widget.update() }
            // Профиль нового игрока ещё не загружен: просим проверку, она загрузит его и перерисует виджет.
            if (myId != null && widget.exists()) checkNow()
        }
        // Закрепили другую пару: виджет сравнения живёт на старых данных, пока не обновится пара.
        subscribe(pinned.pinned, skipFirst = true) { pin ->
            logFailure(TAG, "redrawing the widgets") { widget.update() }
            if (pin != null && widget.compareWidgetIds().isNotEmpty()) checkNow()
        }
        subscribe(theme.appearance.map { it.theme }, skipFirst = true) { widget.update() }
    }

    /**
     * Одна подписка на поток настроек. Сбой в обработчике одного значения только пишется в лог, подписка живёт
     * дальше. Сбой чтения самого потока (`IOException` из DataStore) повторяется без предела с растущей паузой
     * ([RETRY_DELAY_MILLIS] ... [MAX_RETRY_DELAY_MILLIS]): подписка должна дожить до следующего запуска, иначе
     * настройки перестали бы следить за расписанием и виджетом. Повтор стоит до `distinctUntilChanged().drop(1)`:
     * иначе после переподписки `drop(1)` съел бы настоящее изменение, а не прежнее значение.
     */
    private fun <T> subscribe(source: Flow<T>, skipFirst: Boolean = false, handle: suspend (T) -> Unit) {
        scope.launch {
            source
                .retryWhen { cause, failures ->
                    // Отмена подписки сюда не доходит: `retryWhen` сам пробрасывает её, не спрашивая условия.
                    Log.w(TAG, "reading a setting failed, attempt ${failures + 1}", cause)
                    delay(retryDelayMillis(failures))
                    true
                }
                .distinctUntilChanged()
                .drop(if (skipFirst) 1 else 0)
                .collect { logFailure(TAG, "handling a change") { handle(it) } }
        }
    }

    private fun retryDelayMillis(failures: Long): Long =
        (RETRY_DELAY_MILLIS shl failures.coerceAtMost(MAX_RETRY_SHIFT).toInt()).coerceAtMost(MAX_RETRY_DELAY_MILLIS)

    /** Приводит расписание в соответствие с тем, что нужно сейчас. */
    suspend fun sync() {
        val widgetExists = widget.exists()
        val notificationsActive = notificationSettings.settings.first().hasActiveTypes
        // Проверка нужна, если есть виджет или включены уведомления хотя бы одного вида.
        if (widgetExists || notificationsActive) {
            val request = PeriodicWorkRequestBuilder<CheckWorker>(PERIOD_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
                .build()
            workManager.enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        } else {
            workManager.cancelUniqueWork(PERIODIC_NAME)
        }
    }

    /**
     * Одна проверка сейчас (например, когда виджет только что поставили). Уже есть ожидающая (ждёт сети или очереди) —
     * ничего не ставим: она прочтёт свежие данные, повторы не копятся. Прежняя только выполняется — она могла
     * прочитать старый список игроков, поэтому ставим ровно одну следом. Чтение состояния и постановка идут под
     * [Mutex], иначе два вызова подряд оба увидели бы «ничего нет». Отмена вызывающего (например, Glance закрыл
     * сессию) работу не прерывает: запрос одноразовый, потерянный не повторится.
     */
    override suspend fun checkNow() {
        withContext(NonCancellable) {
            nowLock.withLock {
                val states = workManager.getWorkInfosForUniqueWorkFlow(NOW_NAME).first().map { it.state }
                val policy = when {
                    states.any { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED } -> return@withLock
                    states.any { it == WorkInfo.State.RUNNING } -> ExistingWorkPolicy.APPEND_OR_REPLACE
                    else -> ExistingWorkPolicy.KEEP
                }
                val request = OneTimeWorkRequestBuilder<CheckWorker>().setConstraints(constraints()).build()
                workManager.enqueueUniqueWork(NOW_NAME, policy, request).await()
            }
        }
    }

    private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    companion object {
        const val PERIODIC_NAME = "followed-check"
        const val NOW_NAME = "followed-check-now"
        const val PERIOD_HOURS = 1L
        private const val BACKOFF_MINUTES = 15L
        private const val TAG = "WorkScheduler"
        private const val RETRY_DELAY_MILLIS = 1_500L
        private const val MAX_RETRY_DELAY_MILLIS = 60_000L
        private const val MAX_RETRY_SHIFT = 6L
    }
}

/** Просьба о разовой проверке: так экран настройки виджета и кнопка обновления не знают про WorkManager. */
interface CheckRequester {
    /**
     * Ставит одну проверку сейчас. Пока прежняя ждёт своей очереди, повтор не плодится; пока она выполняется,
     * ставится ровно одна следом (выполняющаяся могла прочитать старые данные). Бросает исключение, если WorkManager
     * не принял работу: вызывающий решает, что с этим делать. Отмена вызывающего запрос не отменяет.
     */
    suspend fun checkNow()
}
