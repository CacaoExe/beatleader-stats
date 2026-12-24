package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * «Global» и страна закреплённого профиля с флагом, как «All maps / Common only» в сравнении.
 * Пока страна неизвестна ([SearchUiState.myCountry]), переключателя нет.
 */
@Composable
internal fun RankingSwitch(
    state: SearchUiState,
    onEvent: (SearchEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val country = state.myCountry ?: return
    BlStatsSegmentedSwitch(
        options = RankingScope.entries,
        selected = state.rankingScope,
        label = {
            when (it) {
                RankingScope.Global -> stringResource(DsR.string.ds_scope_global)
                RankingScope.Country ->
                    stringResource(R.string.search_scope_country, countryFlagEmoji(country), country)
            }
        },
        onSelect = { onEvent(SearchEvent.RankingScopeSelected(it)) },
        modifier = modifier.fillMaxWidth(),
    )
}
