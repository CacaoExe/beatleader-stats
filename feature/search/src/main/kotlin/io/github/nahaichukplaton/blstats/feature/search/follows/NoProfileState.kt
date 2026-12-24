package io.github.nahaichukplaton.blstats.feature.search.follows

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.feature.search.R
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Пустой экран подписок и активности, пока профиль не закреплён: текст и кнопка поиска игрока.
 * Прокручивается: на крупном шрифте и в альбомной ориентации не помещается целиком.
 */
@Composable
internal fun NoProfileState(description: String, onFindPlayer: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(title = stringResource(DsR.string.ds_pin_a_profile), description = description)
        BlStatsButton(text = stringResource(R.string.follows_find_player), onClick = onFindPlayer)
    }
}
