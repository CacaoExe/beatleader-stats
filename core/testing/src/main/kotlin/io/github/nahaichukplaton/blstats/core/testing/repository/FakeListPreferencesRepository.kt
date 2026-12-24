package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [ListPreferencesRepository] в памяти с теми же правилами, что и у DataStore-реализации. */
class FakeListPreferencesRepository(
    initialSortNames: Map<SortScope, String> = emptyMap(),
    initialOnlyCommon: Boolean? = null,
    initialLeaderboardCountry: Boolean? = null,
    initialClanHistoryExpanded: Boolean? = null,
    initialProfileHistoryExpanded: Boolean? = null,
) : ListPreferencesRepository {
    private val sortNames = MutableStateFlow(initialSortNames)
    private val onlyCommon = MutableStateFlow(initialOnlyCommon)
    private val leaderboardCountryFlow = MutableStateFlow(initialLeaderboardCountry)
    private val clanHistoryExpandedFlow = MutableStateFlow(initialClanHistoryExpanded)
    private val profileHistoryExpandedFlow = MutableStateFlow(initialProfileHistoryExpanded)

    override fun sortName(scope: SortScope): Flow<String?> = sortNames.map { it[scope] }

    override suspend fun setSortName(scope: SortScope, name: String) {
        sortNames.update { it + (scope to name) }
    }

    override val compareOnlyCommon: Flow<Boolean?> = onlyCommon

    override suspend fun setCompareOnlyCommon(value: Boolean) {
        onlyCommon.value = value
    }

    override val leaderboardCountry: Flow<Boolean?> = leaderboardCountryFlow

    override suspend fun setLeaderboardCountry(value: Boolean) {
        leaderboardCountryFlow.value = value
    }

    override val clanHistoryExpanded: Flow<Boolean?> = clanHistoryExpandedFlow

    override suspend fun setClanHistoryExpanded(value: Boolean) {
        clanHistoryExpandedFlow.value = value
    }

    override val profileHistoryExpanded: Flow<Boolean?> = profileHistoryExpandedFlow

    override suspend fun setProfileHistoryExpanded(value: Boolean) {
        profileHistoryExpandedFlow.value = value
    }
}
