package io.github.nahaichukplaton.blstats.background

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationBaselineStore
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationDetector
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationHistoryRepository
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.data.notification.ScoreLookup
import io.github.nahaichukplaton.blstats.core.data.repository.FollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.notification.AlertNotifier
import io.github.nahaichukplaton.blstats.widget.MAX_WIDGET_PLAYERS
import io.github.nahaichukplaton.blstats.widget.WidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.WidgetController
import io.github.nahaichukplaton.blstats.widget.WidgetTargets
import io.github.nahaichukplaton.blstats.widget.widgetTargets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Одна фоновая проверка: обновляет игроков виджетов (свой профиль и выбранные), смотрит свежие скоры подписок,
 * показывает уведомления (или напоминание закрепить профиль) и обновляет виджет. Вызывается из [CheckWorker].
 *
 * Запросов к BeatLeader немного: профили игроков виджетов (не больше [MAX_WIDGET_PLAYERS]), профили и скоры подписок
 * (`FollowedActivityRepository` ограничивает их сам) и не больше нескольких проверок скоров детектором.
 */
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
@Singleton
class BackgroundCheck @Inject constructor(
    private val myProfile: MyProfileRepository,
    private val players: PlayerRepository,
    private val followed: FollowedActivityRepository,
    private val scores: ScoreRepository,
    private val notificationSettings: NotificationSettingsRepository,
    private val baselines: NotificationBaselineStore,
    private val detector: NotificationDetector,
    private val notifier: AlertNotifier,
    private val history: NotificationHistoryRepository,
    private val widget: WidgetController,
    private val widgetConfigs: WidgetConfigStore,
    private val compareWidgets: CompareWidgetBackground,
    private val profileReminder: ProfileReminder,
    private val checkLog: BackgroundCheckLog,
    private val log: BackgroundLog,
    private val clock: Clock,
    @BackgroundDispatcher private val dispatcher: CoroutineDispatcher,
) {
    /** Периодическая и разовая работа могут совпасть по времени; проверки идут строго по очереди. */
    private val lock = Mutex()

    /** @return `true`, если сеть не отвечала и стоит повторить позже. */
    suspend fun run(): Boolean = lock.withLock { withContext(dispatcher) { runLocked() } }

    private suspend fun runLocked(): Boolean {
        val myId = myProfile.myPlayerId.first()
        val settings = notificationSettings.settings.first()
        // До запросов к сети: они долгие, и профиль за это время могут закрепить.
        profileReminder.check(settings.hasActiveTypes)
        var failed = refreshWidgetPlayers(myId)
        if (myId != null && settings.hasActiveTypes) {
            failed = checkFollowed(myId, settings) || failed
        }
        widget.update()
        // Время пишем и после неудачной проверки: оно показывает, что система запускает работу, а не что сеть цела.
        // Сбой записи статуса не должен ронять воркер и терять `failed`: статус нужен только настройкам.
        try {
            checkLog.markChecked(clock.instant())
        } catch (e: IOException) {
            log.warn("Could not store the time of the check", e)
        }
        return failed
    }

    /**
     * Обновляет игроков, которых показывают виджеты (свой профиль и выбранные в настройках), не больше
     * [MAX_WIDGET_PLAYERS]: по запросу профиля на игрока, плюс по запросу последнего скора там, где он включён.
     * Настройки виджетов, которых уже нет, заодно удаляются. Пустой список не доказывает, что виджетов нет
     * (после обновления приложения Glance может не найти их по имени класса), поэтому настройки при нём не
     * стираем; снятый виджет чистит `onDeleted` приёмника.
     *
     * @return `true`, если сеть не отвечала.
     */
    private suspend fun refreshWidgetPlayers(myId: String?): Boolean {
        // Настройки читаем раньше списка виджетов: только что привязанный виджет с уже записанной настройкой
        // не должен выглядеть «устаревшим» из-за того, что в старый список он не попал.
        val configs = widgetConfigs.all()
        val compareConfigs = compareWidgets.configs()
        val widgetIds = widget.widgetIds()
        val compareIds = widget.compareWidgetIds()
        var failed = false
        val refreshed = mutableListOf<String>()
        var scored = emptySet<String>()
        val targets = widgetTargets(widgetIds, configs, myId)
        if (widgetIds.isNotEmpty()) {
            targets.staleConfigIds.forEach { widgetConfigs.delete(it) }
            failed = refreshProfiles(targets)
            refreshed += targets.profiles
            scored = targets.lastScores
        }
        // Виджеты сравнения обновляются и без виджета профиля: пара берётся в тот же потолок игроков.
        return compareWidgets.refresh(compareIds, compareConfigs, myId, refreshed, scored) || failed
    }

    /** Профили игроков виджетов профиля и их последние скоры. */
    private suspend fun refreshProfiles(targets: WidgetTargets): Boolean {
        var failed = false
        for (id in targets.profiles) {
            val profile = players.refreshPlayer(id, force = true)
            if (profile is DataResult.Failure) failed = failed || profile.shouldRetry()
            if (id in targets.lastScores) {
                val latest = scores.refreshLatestScore(id)
                if (latest is DataResult.Failure) failed = failed || latest.shouldRetry()
            }
            // Отметку ставим после скора: открытый виджет перечитывает последний скор вслед за ней (`observe`).
            if (profile !is DataResult.Failure) widgetConfigs.markRefreshed(id, clock.instant())
        }
        return failed
    }

    /** @return `true`, если обновить ленту подписок не удалось. */
    private suspend fun checkFollowed(myId: String, settings: NotificationSettings): Boolean {
        val progress = followed.refreshScores(myId).lastOrNull()
        // Лента не обновилась: отметки не двигаем, пропущенные скоры придут со следующей удачной проверкой.
        if (progress?.error != null) return true
        val result = detector.detect(
            ownerId = myId,
            settings = settings,
            feed = followed.observeScores(myId).first(),
            baselines = baselines.load(),
            lookup = RepositoryScoreLookup(scores, myId),
        )
        // Отметки сохраняем до показа: сбой уведомления не должен слать те же скоры снова.
        baselines.save(result.baselines)
        // В историю идут все найденные, а не только показанные, и до показа: история не зависит от того,
        // разрешены ли уведомления системой.
        recordHistory(result.all)
        notifier.show(result.shown, result.overflow)
        return false
    }

    /** Сбой записи истории не должен ни ронять проверку, ни мешать показу: он только попадает в лог. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun recordHistory(alerts: List<NotificationAlert>) {
        if (alerts.isEmpty()) return
        try {
            history.record(alerts, clock.instant())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.warn("Could not record the notification history", e)
        }
    }
}

/** [ScoreLookup] поверх репозитория скоров; ошибка сети — «нет данных». */
private class RepositoryScoreLookup(
    private val scores: ScoreRepository,
    private val myId: String,
) : ScoreLookup {
    override suspend fun myScoreOn(key: LeaderboardKey): Score? =
        (scores.getScoreOnMap(myId, key, force = false) as? DataResult.Success)?.data

    override suspend fun bestScoreOf(playerId: String): Score? =
        (scores.getTopScores(playerId, TOP_COUNT, force = true) as? DataResult.Success)?.data?.firstOrNull()
}

/**
 * Сколько лучших скоров запрашивать у подписанного игрока. Топ игрока в кэше один на игрока (его же читает
 * сравнение, там 50), и запись короткого списка обрезала бы его. Берём столько же, сколько сравнение.
 */
private const val TOP_COUNT = 50

/** «Нет такого игрока» повтор не исправит: такой сбой не должен гонять проверку по кругу. */
internal fun DataResult.Failure.shouldRetry(): Boolean = error != DataError.NotFound
