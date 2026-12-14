package io.github.nahaichukplaton.blstats.widget

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.Duration

/** Настройка, взятая для отрисовки; [adoptedPending] — она из ожидающей и данные виджета ещё не загружены. */
data class Resolved<C>(val config: C, val adoptedPending: Boolean)

/** Настройки виджетов одного вида по `appWidgetId` и «ожидающая» настройка нового виджета. */
@Suppress("TooManyFunctions") // одно хранилище: настройки и ожидающая настройка
interface ConfigStorage<C : Any> : WidgetConfigSlots<C> {
    suspend fun delete(widgetId: Int)

    /** Все сохранённые настройки: `appWidgetId` -> настройка. */
    suspend fun all(): Map<Int, C>

    /**
     * Отдаёт виджету ожидающую настройку, если у него своей ещё нет, и в любом случае стирает её. Всё одним атомарным
     * изменением: повторный вызов ничего не берёт.
     *
     * @return `true`, если настройка взята.
     */
    suspend fun adoptPending(widgetId: Int): Boolean

    /**
     * Настройка для отрисовки: своя, либо ожидающая (берётся как в [adoptPending]), либо по умолчанию.
     * Умолчание тоже сохраняется, чтобы виджет без настроек «брал» ожидающую только один раз, при первой отрисовке.
     */
    suspend fun configFor(widgetId: Int): Resolved<C>

    /** Настройка виджета по мере изменений; `null`, пока её нет (или после удаления). */
    fun observe(widgetId: Int): Flow<C?>
}

/**
 * Настройки виджетов одного вида в общем `DataStore<Preferences>` (второй DataStore на тот же файл падает): JSON по
 * `appWidgetId` под ключом `<prefix><id>` и одна «ожидающая» настройка под своими двумя ключами. Виды виджетов
 * различаются префиксом и ключами ожидающей настройки, поэтому не видят и не забирают чужие.
 */
@Suppress("LongParameterList", "TooManyFunctions") // параметры — всё, чем вид отличается от другого
internal class PrefixedConfigStorage<C : Any>(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
    private val prefix: String,
    pendingKeyName: String,
    pendingAtKeyName: String,
    private val serializer: KSerializer<C>,
    private val default: () -> C,
    private val sanitize: (C) -> C,
    private val pendingTtl: Duration,
) : ConfigStorage<C> {
    private val pendingKey = stringPreferencesKey(pendingKeyName)
    private val pendingAtKey = longPreferencesKey(pendingAtKeyName)

    override suspend fun get(widgetId: Int): C? = decode(dataStore.data.first()[configKey(widgetId)])

    override suspend fun save(widgetId: Int, config: C) {
        dataStore.edit {
            it[configKey(widgetId)] = encode(config)
            removePending(it)
        }
    }

    override suspend fun delete(widgetId: Int) {
        dataStore.edit { it.remove(configKey(widgetId)) }
    }

    override suspend fun all(): Map<Int, C> {
        val result = mutableMapOf<Int, C>()
        for ((key, value) in dataStore.data.first().asMap()) {
            val id = key.name.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)?.toIntOrNull()
            val config = id?.let { decode(value as? String) }
            if (id != null && config != null) result[id] = config
        }
        return result
    }

    override suspend fun savePending(config: C) {
        dataStore.edit {
            it[pendingKey] = encode(config)
            it[pendingAtKey] = clock.millis()
        }
    }

    override suspend fun clearPending() {
        dataStore.edit(::removePending)
    }

    override suspend fun pending(): C? = validPending(dataStore.data.first())

    override suspend fun adoptPending(widgetId: Int): Boolean {
        var adopted = false
        dataStore.edit { prefs ->
            if (prefs[configKey(widgetId)] == null) {
                val pending = validPending(prefs)
                if (pending != null) {
                    prefs[configKey(widgetId)] = encode(pending)
                    adopted = true
                }
            }
            // Виджет со своей настройкой ожидающую не берёт, и она не должна достаться следующему.
            removePending(prefs)
        }
        return adopted
    }

    override suspend fun configFor(widgetId: Int): Resolved<C> {
        var result = Resolved(default(), adoptedPending = false)
        dataStore.edit { prefs ->
            val own = decode(prefs[configKey(widgetId)])
            if (own != null) {
                result = Resolved(own, adoptedPending = false)
            } else {
                val pending = validPending(prefs)
                result = Resolved(pending ?: default(), adoptedPending = pending != null)
                prefs[configKey(widgetId)] = encode(result.config)
                removePending(prefs)
            }
        }
        return result
    }

    override fun observe(widgetId: Int): Flow<C?> =
        dataStore.data.map { decode(it[configKey(widgetId)]) }.distinctUntilChanged()

    /** Просроченная ожидающая настройка не годится и стирается вместе с остальными при первом изменении. */
    private fun validPending(prefs: Preferences): C? {
        val at = prefs[pendingAtKey] ?: return null
        val age = Duration.ofMillis(clock.millis() - at)
        return if (age > pendingTtl || age.isNegative) null else decode(prefs[pendingKey])
    }

    private fun removePending(prefs: MutablePreferences) {
        prefs.remove(pendingKey)
        prefs.remove(pendingAtKey)
    }

    private fun configKey(widgetId: Int) = stringPreferencesKey("$prefix$widgetId")

    private fun encode(config: C): String = json.encodeToString(serializer, config)

    /** Битая или чужая запись считается отсутствующей: виджет получит умолчание, а не упадёт. */
    private fun decode(raw: String?): C? =
        raw?.let { runCatching { sanitize(json.decodeFromString(serializer, it)) }.getOrNull() }

    private companion object {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}
