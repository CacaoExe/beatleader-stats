@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.widget

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsDropdownMenu
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch

/**
 * Экран настройки виджета: сверху живое превью, ниже настройки, внизу «Done» и «Cancel».
 * Превью рисует то же содержимое Glance, что и сам виджет ([WidgetGlancePreview]).
 */
@Composable
fun WidgetConfigScreen(
    state: WidgetConfigUiState,
    onEvent: (WidgetConfigEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    WidgetConfigScaffold(
        config = state.config,
        isSaving = state.isSaving,
        onCancel = { onEvent(WidgetConfigEvent.Cancel) },
        onDone = { onEvent(WidgetConfigEvent.Done) },
        preview = { config ->
            PreviewArea(
                choices = state.previewChoices,
                selected = state.previewChoice,
                onSelect = { onEvent(WidgetConfigEvent.PreviewSizeSelected(it)) },
                appearance = config.appearance,
            ) { WidgetGlancePreview(state.previewModel, state.previewSize) }
        },
        settings = { config -> Settings(state, config) { onEvent(WidgetConfigEvent.ConfigChanged(it)) } },
        modifier = modifier,
    )
}

@Composable
private fun SizeWarning(hints: WidgetSizeHints) {
    val resources = LocalContext.current.resources
    val rows = sizeWarningText(resources, hints)
    val arrangement = hints.arrangement?.let { resources.getString(it.label()) }
    BlStatsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (rows != null) Text(rows, style = MaterialTheme.typography.bodyMedium)
            if (arrangement != null) Text(arrangement, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Текст про строки, которые не вошли; `null`, если таких нет. Названия собираются здесь, не в Composable. */
internal fun sizeWarningText(resources: Resources, hints: WidgetSizeHints): String? {
    if (hints.hiddenRows.isEmpty()) return null
    val names = hints.hiddenRows.joinToString(", ") { resources.getString(it.optionLabel()) }
    return resources.getString(R.string.widget_size_warning, names)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Settings(state: WidgetConfigUiState, config: WidgetConfig, onChange: (WidgetConfig) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    // Перетаскивание ползунка непрозрачности меняет настройку каждый кадр, а подсказки от неё не зависят.
    val hints = remember(config.layoutOnly(), state.profile, state.previewSize, fontScale) {
        widgetSizeHints(config, state.profile, state.previewSize, fontScale)
    }
    PlayerPicker(state, config, onChange)

    BackgroundSection(
        background = config.background,
        opacity = config.backgroundOpacity,
        transparentText = config.transparentText,
        onBackground = { onChange(config.copy(background = it)) },
        onOpacity = { onChange(config.copy(backgroundOpacity = it)) },
        onTransparentText = { onChange(config.copy(transparentText = it)) },
    )

    Section(R.string.widget_config_alignment) {
        BlStatsSegmentedSwitch(
            options = WidgetAlignment.entries,
            selected = config.alignment,
            label = { stringResource(it.label()) },
            onSelect = { onChange(config.copy(alignment = it)) },
        )
    }
    TextSizeSection(config.textSize) { onChange(config.copy(textSize = it)) }
    Section(R.string.widget_config_arrangement) {
        BlStatsSegmentedSwitch(
            options = WidgetArrangement.entries,
            selected = config.arrangement,
            label = { stringResource(it.label()) },
            onSelect = { onChange(config.copy(arrangement = it)) },
        )
    }

    if (!hints.isEmpty) SizeWarning(hints)
    Section(R.string.widget_config_show) {
        ProfileToggle(R.string.widget_show_avatar, config.showAvatar, WidgetOption.Avatar, hints) {
            onChange(config.copy(showAvatar = it))
        }
        ProfileToggle(R.string.widget_show_name, config.showName, WidgetOption.Name, hints) {
            onChange(config.copy(showName = it))
        }
        ProfileToggle(R.string.widget_show_country, config.showCountry, WidgetOption.Country, hints) {
            onChange(config.copy(showCountry = it))
        }
        ProfileToggle(R.string.widget_show_weekly_change, config.showWeeklyChange, WidgetOption.WeeklyChange, hints) {
            onChange(config.copy(showWeeklyChange = it))
        }
        ProfileToggle(
            R.string.widget_show_skill_triangle,
            config.showSkillTriangle,
            WidgetOption.SkillTriangle,
            hints,
        ) { onChange(config.copy(showSkillTriangle = it)) }
        ProfileToggle(R.string.widget_show_last_score, config.showLastScore, WidgetOption.LastScore, hints) {
            onChange(config.copy(showLastScore = it))
        }
        ProfileToggle(R.string.widget_show_updated_at, config.showUpdatedAt, WidgetOption.UpdatedAt, hints) {
            onChange(config.copy(showUpdatedAt = it))
        }
    }

    Section(R.string.widget_config_tap_action) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetTapAction.entries.forEach { option ->
                FilterChip(
                    selected = config.tapAction == option,
                    onClick = { onChange(config.copy(tapAction = option)) },
                    label = { Text(stringResource(option.label())) },
                )
            }
        }
    }
}

@Composable
private fun PlayerPicker(state: WidgetConfigUiState, config: WidgetConfig, onChange: (WidgetConfig) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = state.players.firstOrNull { it.id == config.playerId }?.name
        ?: (state.profile as? WidgetState.Profile)?.name?.takeIf { config.playerId != null }
        ?: stringResource(R.string.widget_config_my_profile)
    Section(R.string.widget_config_player) {
        Box {
            BlStatsButton(
                text = selectedName,
                onClick = { expanded = true },
                style = BlStatsButtonStyle.Secondary,
            )
            BlStatsDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.widget_config_my_profile)) },
                    onClick = {
                        expanded = false
                        onChange(config.copy(playerId = null))
                    },
                )
                state.players.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.name) },
                        onClick = {
                            expanded = false
                            onChange(config.copy(playerId = option.id))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileToggle(
    labelRes: Int,
    checked: Boolean,
    option: WidgetOption,
    hints: WidgetSizeHints,
    onCheckedChange: (Boolean) -> Unit,
) {
    Toggle(
        labelRes = labelRes,
        checked = checked,
        hiddenAtSize = option in hints.hiddenRows,
        fitsAtSize = option in hints.fits,
        onCheckedChange = onCheckedChange,
    )
}

private fun WidgetArrangementNotice.label() = when (this) {
    WidgetArrangementNotice.SideBySide -> R.string.widget_size_stacked_to_side
    WidgetArrangementNotice.Stacked -> R.string.widget_size_side_to_stacked
    WidgetArrangementNotice.RankHidden -> R.string.widget_size_rank_hidden
    WidgetArrangementNotice.RankInHeader -> R.string.widget_size_rank_in_header
}

private fun WidgetOption.optionLabel() = when (this) {
    WidgetOption.Avatar -> R.string.widget_option_avatar
    WidgetOption.Name -> R.string.widget_option_name
    WidgetOption.Country -> R.string.widget_option_country
    WidgetOption.WeeklyChange -> R.string.widget_option_weekly_change
    WidgetOption.SkillTriangle -> R.string.widget_option_skill_triangle
    WidgetOption.LastScore -> R.string.widget_option_last_score
    WidgetOption.UpdatedAt -> R.string.widget_option_updated_at
    WidgetOption.Stacked -> R.string.widget_arrangement_stacked
}

private fun WidgetArrangement.label() = when (this) {
    WidgetArrangement.SideBySide -> R.string.widget_arrangement_side_by_side
    WidgetArrangement.Stacked -> R.string.widget_arrangement_stacked
}

private fun WidgetTapAction.label() = when (this) {
    WidgetTapAction.OpenApp -> R.string.widget_tap_open_app
    WidgetTapAction.OpenProfile -> R.string.widget_tap_open_profile
    WidgetTapAction.OpenLastScore -> R.string.widget_tap_open_last_score
}
