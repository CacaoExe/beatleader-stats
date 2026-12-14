package io.github.nahaichukplaton.blstats.feature.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.designsystem.component.PaletteSwatch
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import kotlinx.coroutines.delay
import java.time.Instant

private const val NOW_REFRESH_MILLIS = 60_000L

@Composable
fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onEvent(SettingsEvent.NotificationPermissionResult(granted))
    }
    val notificationsEnabled = state.notifications.enabled
    LifecycleStartEffect(viewModel, notificationsEnabled) {
        viewModel.onEvent(SettingsEvent.ScreenShown)
        // Разрешение могли отозвать в системных настройках, пока уведомления были включены.
        if (notificationsEnabled && !context.canPostNotifications()) {
            viewModel.onEvent(SettingsEvent.NotificationPermissionResult(granted = false))
        }
        // Пользователь мог снять экономию батареи в системных настройках и вернуться сюда.
        viewModel.onEvent(SettingsEvent.BatteryOptimizationChecked(context.isBatteryOptimized()))
        onStopOrDispose {}
    }
    val versionName = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    // «Last check: 5m ago» устаревает, пока экран открыт: время обновляется раз в минуту.
    val now by produceState(initialValue = Instant.now()) {
        while (true) {
            delay(NOW_REFRESH_MILLIS)
            value = Instant.now()
        }
    }
    SettingsScreen(
        state = state,
        versionName = versionName,
        now = now,
        onEvent = { event ->
            when {
                // Включить уведомления можно только с разрешением: сначала просим его, ответ придёт событием.
                event is SettingsEvent.NotificationsToggled && event.enabled && !context.canPostNotifications() ->
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                event is SettingsEvent.OpenNotificationSettings -> context.openNotificationSettings()
                event is SettingsEvent.OpenBatterySettings -> context.openBatterySettings()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

/**
 * @param versionName версия приложения для раздела «О приложении».
 * @param now текущее время для подписи «Last check: 5m ago».
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    versionName: String,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
    now: Instant = Instant.now(),
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        SectionTitle(R.string.settings_section_appearance)
        AppearanceRow(titleRes = R.string.settings_colors) {
            AppearancePicker(
                options = ThemeChoice.entries,
                selected = state.theme,
                label = { stringResource(it.labelRes()) },
                onSelect = { onEvent(SettingsEvent.ThemeSelected(it)) },
                preview = { choice ->
                    PaletteSwatch(choice.palette(), state.buttonShape.shapes(), Modifier.fillMaxSize())
                },
            )
        }
        AppearanceRow(titleRes = R.string.settings_buttons) {
            AppearancePicker(
                options = ButtonShapeChoice.entries,
                selected = state.buttonShape,
                label = { stringResource(it.labelRes()) },
                onSelect = { onEvent(SettingsEvent.ButtonShapeSelected(it)) },
                preview = { choice ->
                    PaletteSwatch(state.theme.palette(), choice.shapes(), Modifier.fillMaxSize())
                },
            )
        }

        SectionDivider()
        SectionTitle(R.string.settings_section_notifications)
        NotificationsSection(state = state, now = now, onEvent = onEvent)

        SectionDivider()
        SectionTitle(R.string.settings_section_widget)
        WidgetSection(state = state, onEvent = onEvent)

        SectionDivider()
        SectionTitle(R.string.settings_section_storage)
        CacheRow(cache = state.cache, onClear = { onEvent(SettingsEvent.ClearCache) })

        SectionDivider()
        SectionTitle(R.string.settings_section_about)
        AboutSection(versionName = versionName)
    }
}

@Composable
internal fun SectionTitle(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() },
    )
}

@Composable
internal fun SectionDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

/** Подпись и сетка превью выбора внешнего вида. */
@Composable
private fun AppearanceRow(@StringRes titleRes: Int, picker: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(titleRes), style = MaterialTheme.typography.bodyLarge)
        picker()
    }
}

@Composable
private fun CacheRow(cache: CacheState, onClear: () -> Unit) {
    val status = when (cache) {
        CacheState.Loading -> stringResource(R.string.settings_cache_loading)
        CacheState.Clearing -> stringResource(R.string.settings_cache_clearing)
        is CacheState.ClearFailed -> stringResource(R.string.settings_cache_failed)
        is CacheState.Ready -> stringResource(
            R.string.settings_cache_size,
            formattedSize(cache.sizeBytes),
        )
    }
    ListItem(
        headlineContent = { Text(text = stringResource(R.string.settings_cache)) },
        supportingContent = {
            Text(text = "$status\n${stringResource(R.string.settings_cache_note)}")
        },
        trailingContent = {
            TextButton(onClick = onClear, enabled = cache.canClear()) {
                Text(text = stringResource(R.string.settings_cache_clear))
            }
        },
        colors = transparentListItem(),
    )
}

@Composable
internal fun transparentListItem() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
private fun formattedSize(bytes: Long): String {
    val size = fileSize(bytes, currentLocale())
    val unitRes = when (size.unit) {
        SizeUnit.Bytes -> R.string.settings_size_bytes
        SizeUnit.Kilobytes -> R.string.settings_size_kb
        SizeUnit.Megabytes -> R.string.settings_size_mb
    }
    return stringResource(unitRes, size.value)
}

private fun CacheState.canClear(): Boolean = when (this) {
    is CacheState.Ready -> sizeBytes > 0
    is CacheState.ClearFailed -> true
    else -> false
}
