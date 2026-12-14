package io.github.nahaichukplaton.blstats.background

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.nahaichukplaton.blstats.core.data.background.BackgroundCheckStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Запись времени фоновой проверки; читают его через [BackgroundCheckStatus]. */
interface BackgroundCheckLog {
    suspend fun markChecked(at: Instant)
}

/** Время проверки в общем `DataStore<Preferences>` (второй DataStore на тот же файл падает). */
@Singleton
internal class DataStoreBackgroundCheckLog @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : BackgroundCheckLog, BackgroundCheckStatus {
    override val lastCheckAt: Flow<Instant?> =
        dataStore.data.map { prefs -> prefs[LastCheckKey]?.let(Instant::ofEpochMilli) }

    override suspend fun markChecked(at: Instant) {
        dataStore.edit { it[LastCheckKey] = at.toEpochMilli() }
    }

    private companion object {
        val LastCheckKey = longPreferencesKey("background_last_check_at")
    }
}
