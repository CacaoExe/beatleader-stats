package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class DataStorePinnedComparisonRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val log: DataLog,
) : PinnedComparisonRepository {
    override val pinned: Flow<PinnedComparison?> = dataStore.data
        .map { preferences ->
            val playerA = preferences[PlayerAKey]?.trim()
            val playerB = preferences[PlayerBKey]?.trim()
            if (playerA.isNullOrEmpty() || playerB.isNullOrEmpty() || playerA == playerB) {
                null
            } else {
                PinnedComparison(playerA, playerB)
            }
        }
        .distinctUntilChanged()

    override suspend fun pin(playerAId: String, playerBId: String) {
        val playerA = playerAId.trim()
        val playerB = playerBId.trim()
        if (playerA.isEmpty() || playerB.isEmpty() || playerA == playerB) return
        dataStore.editOrLog(log, "store the pinned comparison") {
            it[PlayerAKey] = playerA
            it[PlayerBKey] = playerB
        }
    }

    override suspend fun unpin() {
        dataStore.editOrLog(log, "remove the pinned comparison") {
            it.remove(PlayerAKey)
            it.remove(PlayerBKey)
        }
    }

    private companion object {
        val PlayerAKey = stringPreferencesKey("pinned_comparison_a")
        val PlayerBKey = stringPreferencesKey("pinned_comparison_b")
    }
}
