package io.github.nahaichukplaton.blstats.core.data.notification

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.nahaichukplaton.blstats.core.data.di.IoDispatcher
import io.github.nahaichukplaton.blstats.core.data.repository.DataLog
import io.github.nahaichukplaton.blstats.core.data.repository.bestEffort
import io.github.nahaichukplaton.blstats.core.data.repository.editOrLog
import io.github.nahaichukplaton.blstats.core.database.dao.NotificationHistoryDao
import io.github.nahaichukplaton.blstats.core.database.entity.NotificationHistoryEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

/**
 * [NotificationHistoryRepository] поверх Room; время последнего просмотра лежит в общем `DataStore<Preferences>`
 * (второй DataStore на тот же файл падает).
 *
 * [record] при сбое базы бросает исключение: его ловит и пишет в лог фоновая проверка. [clearAll] и [markSeen]
 * зовутся из ViewModel, поэтому их сбой только попадает в лог: экран читает базу и покажет, что осталось.
 */
internal class RoomNotificationHistoryRepository @Inject constructor(
    private val dao: NotificationHistoryDao,
    private val dataStore: DataStore<Preferences>,
    private val log: DataLog,
    @IoDispatcher private val dispatcher: CoroutineDispatcher,
) : NotificationHistoryRepository {
    override fun observe(): Flow<List<NotificationRecord>> =
        dao.observeAll().map { rows -> rows.mapNotNull { it.toRecord() } }

    override val hasUnread: Flow<Boolean> = combine(
        dao.observeLatestDetectedAt(),
        dataStore.data.map { it[SeenAtKey] ?: 0L },
    ) { latest, seenAt -> latest != null && latest > seenAt }.distinctUntilChanged()

    override suspend fun record(alerts: List<NotificationAlert>, detectedAt: Instant) {
        if (alerts.isEmpty()) return
        val entries = alerts.map { it.toEntity(detectedAt) }
        withContext(dispatcher) { dao.insertAll(entries) }
    }

    override suspend fun clearAll() {
        log.bestEffort("clear the notification history") { withContext(dispatcher) { dao.clear() } }
    }

    override suspend fun lastSeenAt(): Instant? =
        dataStore.data.first()[SeenAtKey]?.let(Instant::ofEpochMilli)

    override suspend fun markSeen(now: Instant) {
        dataStore.editOrLog(log, "store the time the history was seen") { it[SeenAtKey] = now.toEpochMilli() }
    }

    private companion object {
        val SeenAtKey = longPreferencesKey("notification_history_seen_at")
    }
}

private fun NotificationAlert.toEntity(detectedAt: Instant): NotificationHistoryEntity {
    val score = followed.score
    return NotificationHistoryEntity(
        type = type.name,
        scoreId = score.id,
        playerId = followed.player.id,
        playerName = followed.player.name,
        avatarUrl = followed.player.avatarUrl,
        leaderboardId = score.leaderboardId,
        mapName = score.map.name,
        coverUrl = score.map.coverUrl,
        difficulty = score.difficulty.difficulty.apiValue,
        mode = score.difficulty.mode,
        accuracy = score.accuracy,
        pp = score.pp,
        mineAccuracy = mine?.accuracy,
        minePp = mine?.pp,
        scorePostedAt = score.postedAt.toEpochMilli(),
        detectedAt = detectedAt.toEpochMilli(),
    )
}

/** Запись с неизвестным видом (из будущей версии) пропускается, а не роняет список. */
private fun NotificationHistoryEntity.toRecord(): NotificationRecord? {
    val kind = NotificationType.entries.firstOrNull { it.name == type } ?: return null
    return NotificationRecord(
        id = id,
        type = kind,
        scoreId = scoreId,
        playerId = playerId,
        playerName = playerName,
        avatarUrl = avatarUrl,
        leaderboardId = leaderboardId,
        mapName = mapName,
        coverUrl = coverUrl,
        difficulty = difficulty,
        mode = mode,
        accuracy = accuracy,
        pp = pp,
        mineAccuracy = mineAccuracy,
        minePp = minePp,
        scorePostedAt = Instant.ofEpochMilli(scorePostedAt),
        detectedAt = Instant.ofEpochMilli(detectedAt),
    )
}
