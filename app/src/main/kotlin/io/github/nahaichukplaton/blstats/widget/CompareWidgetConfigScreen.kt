@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard

/** Экран настройки виджета сравнения: сверху живое превью, ниже настройки, внизу «Done» и «Cancel». */
@Composable
fun CompareWidgetConfigScreen(
    state: CompareWidgetConfigUiState,
    onEvent: (CompareWidgetConfigEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    WidgetConfigScaffold(
        config = state.config,
        isSaving = state.isSaving,
        onCancel = { onEvent(CompareWidgetConfigEvent.Cancel) },
        onDone = { onEvent(CompareWidgetConfigEvent.Done) },
        preview = { config ->
            PreviewArea(
                choices = state.previewChoices,
                selected = state.previewChoice,
                onSelect = { onEvent(CompareWidgetConfigEvent.PreviewSizeSelected(it)) },
                appearance = config.appearance,
            ) { CompareGlancePreview(state.previewModel, state.previewSize) }
        },
        settings = { config -> Settings(state, config) { onEvent(CompareWidgetConfigEvent.ConfigChanged(it)) } },
        modifier = modifier,
    )
}

@Composable
private fun SizeWarning(hints: CompareSizeHints) {
    val resources = LocalContext.current.resources
    val names = hints.hiddenRows.joinToString(", ") { resources.getString(it.optionLabel()) }
    BlStatsCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = resources.getString(R.string.widget_size_warning, names),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Settings(
    state: CompareWidgetConfigUiState,
    config: CompareWidgetConfig,
    onChange: (CompareWidgetConfig) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    // Ползунок непрозрачности меняет настройки каждый кадр, а на подсказки размера он не влияет.
    val hints = remember(config.layoutOnly(), state.state, state.previewSize, fontScale) {
        compareSizeHints(config, state.state, state.previewSize, fontScale)
    }
    if (state.state is CompareWidgetState.NoPin) HintLine(R.string.widget_compare_config_no_pin)

    BackgroundSection(
        background = config.background,
        opacity = config.backgroundOpacity,
        transparentText = config.transparentText,
        onBackground = { onChange(config.copy(background = it)) },
        onOpacity = { onChange(config.copy(backgroundOpacity = it)) },
        onTransparentText = { onChange(config.copy(transparentText = it)) },
    )
    TextSizeSection(config.textSize) { onChange(config.copy(textSize = it)) }

    if (!hints.isEmpty) SizeWarning(hints)
    Section(R.string.widget_config_show) {
        CompareOption.entries.forEach { option ->
            Toggle(
                labelRes = option.toggleLabel(),
                checked = config.isShown(option),
                hiddenAtSize = option in hints.hiddenRows,
                fitsAtSize = option in hints.fits,
                onCheckedChange = { onChange(config.shown(option, it)) },
            )
        }
    }

    Section(R.string.widget_config_tap_action) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompareTapAction.entries.forEach { option ->
                FilterChip(
                    selected = config.tapAction == option,
                    onClick = { onChange(config.copy(tapAction = option)) },
                    label = { Text(stringResource(option.label())) },
                )
            }
        }
    }
}

internal fun CompareWidgetConfig.isShown(option: CompareOption): Boolean = when (option) {
    CompareOption.Avatars -> showAvatars
    CompareOption.Names -> showNames
    CompareOption.Pp -> showPp
    CompareOption.WeeklyChange -> showWeeklyChange
    CompareOption.Ranks -> showRanks
    CompareOption.PpDifference -> showPpDifference
    CompareOption.Wins -> showWins
    CompareOption.LastScore -> showLastScore
    CompareOption.UpdatedAt -> showUpdatedAt
}

internal fun CompareWidgetConfig.shown(option: CompareOption, value: Boolean): CompareWidgetConfig = when (option) {
    CompareOption.Avatars -> copy(showAvatars = value)
    CompareOption.Names -> copy(showNames = value)
    CompareOption.Pp -> copy(showPp = value)
    CompareOption.WeeklyChange -> copy(showWeeklyChange = value)
    CompareOption.Ranks -> copy(showRanks = value)
    CompareOption.PpDifference -> copy(showPpDifference = value)
    CompareOption.Wins -> copy(showWins = value)
    CompareOption.LastScore -> copy(showLastScore = value)
    CompareOption.UpdatedAt -> copy(showUpdatedAt = value)
}

private fun CompareOption.toggleLabel() = when (this) {
    CompareOption.Avatars -> R.string.widget_compare_show_avatars
    CompareOption.Names -> R.string.widget_compare_show_names
    CompareOption.Pp -> R.string.widget_compare_show_pp
    CompareOption.WeeklyChange -> R.string.widget_compare_show_weekly
    CompareOption.Ranks -> R.string.widget_compare_show_ranks
    CompareOption.PpDifference -> R.string.widget_compare_show_pp_difference
    CompareOption.Wins -> R.string.widget_compare_show_wins
    CompareOption.LastScore -> R.string.widget_compare_show_last_score
    CompareOption.UpdatedAt -> R.string.widget_compare_show_updated_at
}

private fun CompareOption.optionLabel() = when (this) {
    CompareOption.Avatars -> R.string.widget_compare_option_avatars
    CompareOption.Names -> R.string.widget_compare_option_names
    CompareOption.Pp -> R.string.widget_compare_option_pp
    CompareOption.WeeklyChange -> R.string.widget_compare_option_weekly
    CompareOption.Ranks -> R.string.widget_compare_option_ranks
    CompareOption.PpDifference -> R.string.widget_compare_option_pp_difference
    CompareOption.Wins -> R.string.widget_compare_option_wins
    CompareOption.LastScore -> R.string.widget_compare_option_last_score
    CompareOption.UpdatedAt -> R.string.widget_compare_option_updated_at
}

private fun CompareTapAction.label() = when (this) {
    CompareTapAction.OpenApp -> R.string.widget_compare_tap_open_app
    CompareTapAction.OpenComparison -> R.string.widget_compare_tap_open_comparison
    CompareTapAction.OpenOpponentScore -> R.string.widget_compare_tap_open_opponent_score
}
