@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.widget

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import kotlin.math.roundToInt

// Части экранов настройки, общие у виджета профиля и виджета сравнения: оба экрана выглядят одинаково.

private const val PERCENT = 100

/** Минимальная высота нажимаемой строки (Material, TalkBack). */
private val MinTouchTarget = 48.dp

@Composable
internal fun Section(titleRes: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

/**
 * Переключатель параметра. [hiddenAtSize] (включён, но размер не пускает) и [fitsAtSize] (выключен, но поместился бы)
 * дают строку-подсказку под названием.
 */
@Composable
internal fun Toggle(
    labelRes: Int,
    checked: Boolean,
    hiddenAtSize: Boolean,
    fitsAtSize: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
            // Включённая строка, которой нет в виджете такого размера: переключатель остаётся рабочим.
            if (hiddenAtSize && checked) {
                HintLine(R.string.widget_hidden_at_size)
            } else if (fitsAtSize && !checked) {
                HintLine(R.string.widget_fits_at_size)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun HintLine(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Каркас экрана настройки: сверху превью, ниже прокручиваемые настройки, внизу «Cancel» и «Done». Пока настройка
 * [config] не загружена, превью и настроек нет, «Done» недоступна.
 */
@Composable
internal fun <C : Any> WidgetConfigScaffold(
    config: C?,
    isSaving: Boolean,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    preview: @Composable (C) -> Unit,
    settings: @Composable (C) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (config != null) {
            preview(config)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                settings(config)
            }
        } else {
            Box(Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BlStatsButton(
                text = stringResource(R.string.widget_config_cancel),
                onClick = onCancel,
                style = BlStatsButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
            BlStatsButton(
                text = stringResource(R.string.widget_config_done),
                onClick = onDone,
                enabled = config != null && !isSaving,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Область превью: чипы размера над живым превью на «обоях». */
@Composable
internal fun PreviewArea(
    choices: List<WidgetPreviewChoice>,
    selected: WidgetPreviewChoice,
    onSelect: (WidgetPreviewChoice) -> Unit,
    appearance: WidgetAppearance,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PreviewSizeChips(choices, selected, onSelect)
        PreviewWallpaper(previewWallpaper(appearance), content)
    }
}

/** Ряд чипов размера превью. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PreviewSizeChips(
    choices: List<WidgetPreviewChoice>,
    selected: WidgetPreviewChoice,
    onSelect: (WidgetPreviewChoice) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { choice ->
            FilterChip(
                selected = selected == choice,
                onClick = { onSelect(choice) },
                label = { Text(stringResource(choice.label())) },
            )
        }
    }
}

/** Фон за превью имитирует обои: на них видно, как ложатся прозрачность и градиент. */
@Composable
internal fun PreviewWallpaper(wallpaper: List<Color>, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(wallpaper))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        ScaledToFit(content)
    }
}

/** Содержимое фиксированного размера, уменьшенное с сохранением пропорций, если шире доступного места. */
@Composable
internal fun ScaledToFit(content: @Composable () -> Unit) {
    Layout(content = content) { measurables, constraints ->
        val placeable = measurables.single().measure(Constraints())
        val scale = minOf(1f, constraints.maxWidth.toFloat() / placeable.width)
        layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

/** Фон, непрозрачность (или цвет текста на прозрачном фоне). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackgroundSection(
    background: WidgetBackground,
    opacity: Float,
    transparentText: WidgetTransparentText,
    onBackground: (WidgetBackground) -> Unit,
    onOpacity: (Float) -> Unit,
    onTransparentText: (WidgetTransparentText) -> Unit,
) {
    Section(R.string.widget_config_background) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetBackground.entries.forEach { option ->
                FilterChip(
                    selected = background == option,
                    onClick = { onBackground(option) },
                    label = { Text(stringResource(option.label())) },
                )
            }
        }
        if (background == WidgetBackground.MaterialYou && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(stringResource(R.string.widget_config_material_you_note), style = MaterialTheme.typography.bodySmall)
        }
        if (background == WidgetBackground.Transparent) {
            Text(stringResource(R.string.widget_config_text_colour), style = MaterialTheme.typography.bodyMedium)
            BlStatsSegmentedSwitch(
                options = WidgetTransparentText.entries,
                selected = transparentText,
                label = { stringResource(it.label()) },
                onSelect = onTransparentText,
            )
        } else {
            val percent = (opacity * PERCENT).roundToInt()
            // Подпись и значение читает сам слайдер (semantics ниже): видимый текст прячем от TalkBack.
            Text(
                text = stringResource(R.string.widget_config_opacity, percent),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clearAndSetSemantics {},
            )
            val opacityLabel = stringResource(R.string.widget_config_opacity_label)
            val opacityState = stringResource(R.string.widget_config_opacity_value, percent)
            Slider(
                value = opacity,
                onValueChange = onOpacity,
                modifier = Modifier.semantics {
                    contentDescription = opacityLabel
                    stateDescription = opacityState
                },
            )
        }
    }
}

@Composable
internal fun TextSizeSection(selected: WidgetTextSize, onSelect: (WidgetTextSize) -> Unit) {
    Section(R.string.widget_config_text_size) {
        BlStatsSegmentedSwitch(
            options = WidgetTextSize.entries,
            selected = selected,
            label = { stringResource(it.label()) },
            onSelect = onSelect,
        )
    }
}

internal fun WidgetPreviewChoice.label() = when (this) {
    WidgetPreviewChoice.Current -> R.string.widget_size_current
    is WidgetPreviewChoice.Preset -> when (size) {
        WidgetPreviewSize.Small -> R.string.widget_size_small
        WidgetPreviewSize.Narrow -> R.string.widget_size_narrow
        WidgetPreviewSize.Medium -> R.string.widget_size_medium
        WidgetPreviewSize.Wide -> R.string.widget_size_wide
        WidgetPreviewSize.Large -> R.string.widget_size_large
    }
}

internal fun WidgetBackground.label() = when (this) {
    WidgetBackground.AppTheme -> R.string.widget_background_app_theme
    WidgetBackground.Dark -> R.string.widget_background_dark
    WidgetBackground.Transparent -> R.string.widget_background_transparent
    WidgetBackground.MaterialYou -> R.string.widget_background_material_you
}

internal fun WidgetTransparentText.label() = when (this) {
    WidgetTransparentText.Light -> R.string.widget_text_colour_light
    WidgetTransparentText.Dark -> R.string.widget_text_colour_dark
}

internal fun WidgetAlignment.label() = when (this) {
    WidgetAlignment.Start -> R.string.widget_alignment_start
    WidgetAlignment.Center -> R.string.widget_alignment_center
    WidgetAlignment.End -> R.string.widget_alignment_end
}

internal fun WidgetTextSize.label() = when (this) {
    WidgetTextSize.Small -> R.string.widget_text_small
    WidgetTextSize.Medium -> R.string.widget_text_medium
    WidgetTextSize.Large -> R.string.widget_text_large
}
