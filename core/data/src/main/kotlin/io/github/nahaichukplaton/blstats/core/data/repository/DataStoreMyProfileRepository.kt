package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class DataStoreMyProfileRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val log: DataLog,
) : MyProfileRepository {
    override val myPlayerId: Flow<String?> = dataStore.data.map { it[MyPlayerIdKey] }.distinctUntilChanged()

    override suspend fun setMyPlayerId(playerId: String?) {
        val id = playerId?.trim().orEmpty()
        dataStore.editOrLog(log, "store my profile") { preferences ->
            if (id.isEmpty()) preferences.remove(MyPlayerIdKey) else preferences[MyPlayerIdKey] = id
        }
    }

    private companion object {
        val MyPlayerIdKey = stringPreferencesKey("my_player_id")
    }
}
