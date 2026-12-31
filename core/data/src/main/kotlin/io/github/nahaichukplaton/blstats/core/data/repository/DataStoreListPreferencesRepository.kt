package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

internal class DataStoreListPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val log: DataLog,
) : ListPreferencesRepository {
    /** Нечитаемое хранилище (в том числе повреждённое) читается как пустое; остальные ошибки проходят. */
    private val preferences: Flow<Preferences> = dataStore.data.catch {
        if (it is IOException) emit(emptyPreferences()) else throw it
    }

    override fun sortName(scope: SortScope): Flow<String?> {
        val key = sortKey(scope)
        return preferences.map { it[key] }.distinctUntilChanged()
    }

    override suspend fun setSortName(scope: SortScope, name: String) {
        dataStore.editOrLog(log, "store the sort order") { it[sortKey(scope)] = name }
    }

    override val compareOnlyCommon: Flow<Boolean?> = preferences
        .map { it[CompareOnlyCommonKey] }
        .distinctUntilChanged()

    override suspend fun setCompareOnlyCommon(value: Boolean) {
        dataStore.editOrLog(log, "store the compare filter") { it[CompareOnlyCommonKey] = value }
    }

    override val leaderboardCountry: Flow<Boolean?> = preferences
        .map { it[LeaderboardCountryKey] }
        .distinctUntilChanged()

    override suspend fun setLeaderboardCountry(value: Boolean) {
        dataStore.editOrLog(log, "store the leaderboard scope") { it[LeaderboardCountryKey] = value }
    }

    override val clanHistoryExpanded: Flow<Boolean?> = preferences
        .map { it[ClanHistoryExpandedKey] }
        .distinctUntilChanged()

    override suspend fun setClanHistoryExpanded(value: Boolean) {
        dataStore.editOrLog(log, "store the clan history state") { it[ClanHistoryExpandedKey] = value }
    }

    override val profileHistoryExpanded: Flow<Boolean?> = preferences
        .map { it[ProfileHistoryExpandedKey] }
        .distinctUntilChanged()

    override suspend fun setProfileHistoryExpanded(value: Boolean) {
        dataStore.editOrLog(log, "store the profile history state") { it[ProfileHistoryExpandedKey] = value }
    }

    private fun sortKey(scope: SortScope) = when (scope) {
        SortScope.Scores -> ScoresSortKey
        SortScope.CompareMaps -> CompareMapsSortKey
        SortScope.ClanRanking -> ClanRankingSortKey
        SortScope.Maps -> MapsSortKey
    }

    private companion object {
        val ScoresSortKey = stringPreferencesKey("sort_scores")
        val CompareMapsSortKey = stringPreferencesKey("sort_compare_maps")
        val ClanRankingSortKey = stringPreferencesKey("sort_clan_ranking")
        val MapsSortKey = stringPreferencesKey("sort_maps")
        val CompareOnlyCommonKey = booleanPreferencesKey("compare_only_common")
        val LeaderboardCountryKey = booleanPreferencesKey("leaderboard_country")
        val ClanHistoryExpandedKey = booleanPreferencesKey("clan_history_expanded")
        val ProfileHistoryExpandedKey = booleanPreferencesKey("profile_history_expanded")
    }
}
