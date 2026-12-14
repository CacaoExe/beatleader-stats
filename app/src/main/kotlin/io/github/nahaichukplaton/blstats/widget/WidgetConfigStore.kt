package io.github.nahaichukplaton.blstats.widget

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Настройки виджетов по `appWidgetId`, «ожидающие» настройки нового виджета и время последнего обновления игроков.
 *
 * Ожидающая настройка ([savePending]) нужна, когда виджет ставят кнопкой из настроек приложения: сначала
 * пользователь выбирает вид, потом система ставит виджет, и у него появляется id. Настройку забирает первый,
 * кто увидит виджет без настроек: приёмник успеха постановки ([adoptPending]) или первая отрисовка ([configFor]).
 */
@Suppress("TooManyFunctions") // одно хранилище: настройки, ожидающая настройка и время обновления
interface WidgetConfigStore : ConfigStorage<WidgetConfig> {
    /** Запоминает, когда данные игрока последний раз успешно загрузили. */
    suspend fun markRefreshed(playerId: String, at: Instant)

    suspend fun refreshedAt(playerId: String): Instant?

    /** [refreshedAt] по мере изменений. */
    fun observeRefreshedAt(playerId: String): Flow<Instant?>

    companion object {
        /** Сколько живёт ожидающая настройка: брошенный диалог не должен достаться чужому виджету. */
        val PENDING_TTL: Duration = Duration.ofMinutes(10)
    }
}

/** [WidgetConfigStore] в общем `DataStore<Preferences>` (второй DataStore на тот же файл падает). */
@Singleton
@Suppress("TooManyFunctions")
internal class DataStoreWidgetConfigStore private constructor(
    private val dataStore: DataStore<Preferences>,
    storage: ConfigStorage<WidgetConfig>,
) : WidgetConfigStore, ConfigStorage<WidgetConfig> by storage {
    @Inject
    constructor(dataStore: DataStore<Preferences>, clock: Clock) : this(
        dataStore,
        PrefixedConfigStorage(
            dataStore = dataStore,
            clock = clock,
            prefix = "widget_config_",
            pendingKeyName = "widget_pending_config",
            pendingAtKeyName = "widget_pending_at",
            serializer = WidgetConfig.serializer(),
            default = ::WidgetConfig,
            sanitize = WidgetConfig::sanitized,
            pendingTtl = WidgetConfigStore.PENDING_TTL,
        ),
    )

    override suspend fun markRefreshed(playerId: String, at: Instant) {
        dataStore.edit { it[refreshedKey(playerId)] = at.toEpochMilli() }
    }

    override suspend fun refreshedAt(playerId: String): Instant? =
        dataStore.data.first()[refreshedKey(playerId)]?.let(Instant::ofEpochMilli)

    override fun observeRefreshedAt(playerId: String): Flow<Instant?> =
        dataStore.data.map { prefs -> prefs[refreshedKey(playerId)]?.let(Instant::ofEpochMilli) }.distinctUntilChanged()

    private companion object {
        fun refreshedKey(playerId: String) = longPreferencesKey("widget_refreshed_$playerId")
    }
}
