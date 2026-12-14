package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

/** Что обновляет Followed Activity: у ленты и у рейтинга своё время последнего успешного обновления. */
internal enum class FollowedRefreshKind(val keyPrefix: String) {
    Scores("followed_scores_refreshed_at_"),
    Ranking("followed_ranking_refreshed_at_"),
}

/**
 * Время последнего успешного обновления Followed Activity в DataStore: отдельно для ленты и рейтинга,
 * отдельно для каждого владельца (закреплённого профиля).
 *
 * Данные моложе [FRESH_FOR] считаются свежими: экран при открытии их не обновляет. Время берётся из
 * инжектируемых [clock], поэтому тестируется без ожидания.
 */
internal class FollowedRefreshTimes @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
) {
    /** Свежи ли данные [kind] владельца [ownerId]; без записи (или со временем из будущего) — нет. */
    suspend fun isFresh(ownerId: String, kind: FollowedRefreshKind): Boolean {
        val refreshedAt = dataStore.data.first()[key(ownerId, kind)] ?: return false
        val age = clock.millis() - refreshedAt
        return age >= 0 && age < FRESH_FOR.inWholeMilliseconds
    }

    /**
     * Запоминает «сейчас» как время успешного обновления. Сбой записи не должен ронять обновление:
     * в худшем случае следующее откроется раньше срока.
     */
    @Suppress("SwallowedException")
    suspend fun markRefreshed(ownerId: String, kind: FollowedRefreshKind) {
        val now = clock.millis()
        try {
            dataStore.edit { it[key(ownerId, kind)] = now }
        } catch (e: IOException) {
            // Время не записано: данные просто останутся «несвежими».
        }
    }

    private fun key(ownerId: String, kind: FollowedRefreshKind) = longPreferencesKey(kind.keyPrefix + ownerId)

    companion object {
        /** Сколько данные считаются свежими. */
        val FRESH_FOR = 10.minutes
    }
}
