package io.github.nahaichukplaton.blstats.core.data.notification

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.nahaichukplaton.blstats.core.data.repository.DataLog
import io.github.nahaichukplaton.blstats.core.data.repository.editOrLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

private val EnabledKey = booleanPreferencesKey("notifications_enabled")
private val BaselinesKey = stringSetPreferencesKey("notification_baselines")

private fun NotificationType.key() = booleanPreferencesKey("notify_${name.lowercase()}")

/** Настройки уведомлений: главный переключатель выключен, виды по умолчанию включены. */
internal class DataStoreNotificationSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val log: DataLog,
) : NotificationSettingsRepository {
    override val settings: Flow<NotificationSettings> = dataStore.data
        .map { preferences ->
            NotificationSettings(
                enabled = preferences[EnabledKey] ?: false,
                types = NotificationType.entries.filter { preferences[it.key()] ?: true }.toSet(),
            )
        }
        .distinctUntilChanged()

    override suspend fun setEnabled(enabled: Boolean) {
        dataStore.editOrLog(log, "store the notifications switch") { preferences ->
            if ((preferences[EnabledKey] ?: false) != enabled) preferences.remove(BaselinesKey)
            preferences[EnabledKey] = enabled
        }
    }

    override suspend fun setTypeEnabled(type: NotificationType, enabled: Boolean) {
        dataStore.editOrLog(log, "store the notification type") { it[type.key()] = enabled }
    }
}

/**
 * Отметки подписанных игроков: набор строк `playerId|timepostMillis|scoreId|maxPp`.
 * Лежат в том же DataStore, что и настройки, чтобы выключение уведомлений сбрасывало их одной записью.
 *
 * Сбой записи [save] бросается намеренно: фоновая проверка сохраняет отметки до показа уведомлений, и без
 * исключения те же скоры показались бы снова.
 */
internal class DataStoreNotificationBaselineStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : NotificationBaselineStore {
    override suspend fun load(): Map<String, PlayerBaseline> =
        dataStore.data.first()[BaselinesKey].orEmpty().mapNotNull { it.decode() }.toMap()

    override suspend fun save(baselines: Map<String, PlayerBaseline>) {
        dataStore.edit { preferences ->
            if (preferences[EnabledKey] != true) return@edit
            preferences[BaselinesKey] = baselines.map { (id, baseline) -> baseline.encode(id) }.toSet()
        }
    }

    private companion object {
        const val SEPARATOR = '|'
        const val FIELDS = 4
        const val PLAYER_ID = 0
        const val POSTED_AT = 1
        const val SCORE_ID = 2
        const val MAX_PP = 3
    }

    private fun PlayerBaseline.encode(playerId: String) =
        listOf(playerId, lastPostedAt.toEpochMilli(), lastScoreId, maxPp).joinToString(SEPARATOR.toString())

    private fun String.decode(): Pair<String, PlayerBaseline>? = runCatching {
        val parts = split(SEPARATOR)
        require(parts.size == FIELDS)
        parts[PLAYER_ID] to PlayerBaseline(
            lastPostedAt = Instant.ofEpochMilli(parts[POSTED_AT].toLong()),
            lastScoreId = parts[SCORE_ID].toLong(),
            maxPp = parts[MAX_PP].toDouble(),
        )
    }.getOrNull()
}
