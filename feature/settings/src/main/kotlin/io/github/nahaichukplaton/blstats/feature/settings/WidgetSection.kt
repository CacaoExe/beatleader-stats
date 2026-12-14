package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton

/**
 * Раздел «Виджет»: кнопки постановки виджетов профиля и сравнения на главный экран (если лаунчер умеет) и всегда
 * подсказка про ручную установку.
 */
@Composable
internal fun WidgetSection(state: SettingsUiState, onEvent: (SettingsEvent) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(R.string.settings_widget_summary), style = MaterialTheme.typography.bodyMedium)
        if (state.widgetPinSupported) {
            BlStatsButton(
                text = stringResource(R.string.settings_widget_add),
                onClick = { onEvent(SettingsEvent.AddWidget) },
            )
            BlStatsButton(
                text = stringResource(R.string.settings_widget_add_compare),
                onClick = { onEvent(SettingsEvent.AddCompareWidget) },
            )
        }
        if (state.widgetPinFailed) {
            Text(
                text = stringResource(R.string.settings_widget_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // На MIUI запрос может молча не сработать, поэтому ручной путь виден всегда.
        val prominent = state.widgetPinFailed || !state.widgetPinSupported
        Text(
            text = stringResource(R.string.settings_widget_manual),
            style = if (prominent) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
