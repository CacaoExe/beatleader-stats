package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.feature.maps.description.DescriptionText
import io.github.nahaichukplaton.blstats.feature.maps.map.StackedFontScale

private val CoverSize = 112.dp

/** Шапка события в том же виде, что у страницы карты, и описание под ней. */
@Composable
internal fun EventHeader(state: EventUiState, onOpenLink: (url: String) -> Unit, modifier: Modifier = Modifier) {
    val cover: @Composable () -> Unit = {
        MapCover(coverUrl = state.imageUrl, mapName = state.name, size = CoverSize, decorative = true)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (LocalDensity.current.fontScale >= StackedFontScale) {
            cover()
            HeaderText(state)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                cover()
                HeaderText(state, Modifier.weight(1f))
            }
        }
        if (state.description.isNotEmpty()) DescriptionText(state.description, onOpenLink)
    }
}

@Composable
private fun HeaderText(state: EventUiState, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = state.name,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (state.endsAt != null) {
            Text(
                text = eventDateText(state.endsAt, state.now),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
