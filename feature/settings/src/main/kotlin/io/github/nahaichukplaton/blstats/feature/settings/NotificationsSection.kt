package io.github.nahaichukplaton.blstats.feature.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.format.relativeTimeText
import java.time.Instant

/** Можно ли показывать уведомления: до Android 13 разрешения на них нет. */
internal fun Context.canPostNotifications(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

@StringRes
private fun NotificationType.labelRes(): Int = when (this) {
    NotificationType.NewScore -> R.string.settings_notify_new_score
    NotificationType.BeatenScore -> R.string.settings_notify_beaten_score
    NotificationType.TopPpPlay -> R.string.settings_notify_top_pp_play
}

/**
 * Раздел «Уведомления»: главный переключатель и, когда он включён, три флажка.
 * Запрос разрешения идёт выше, в `SettingsRoute`; здесь только отображение и события.
 */
@Composable
internal fun NotificationsSection(state: SettingsUiState, now: Instant, onEvent: (SettingsEvent) -> Unit) {
    val settings = state.notifications
    ListItem(
        headlineContent = { Text(text = stringResource(R.string.settings_notifications)) },
        supportingContent = { Text(text = stringResource(R.string.settings_notifications_summary)) },
        trailingContent = { Switch(checked = settings.enabled, onCheckedChange = null) },
        colors = transparentListItem(),
        modifier = Modifier.toggleable(
            value = settings.enabled,
            role = Role.Switch,
            onValueChange = { onEvent(SettingsEvent.NotificationsToggled(it)) },
        ),
    )
    if (state.notificationPermissionDenied) {
        Text(
            text = stringResource(R.string.settings_notifications_denied),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        TextButton(
            onClick = { onEvent(SettingsEvent.OpenNotificationSettings) },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Text(text = stringResource(R.string.settings_notifications_open_settings))
        }
    }
    if (settings.enabled) {
        NotificationType.entries.forEach { type ->
            val checked = type in settings.types
            ListItem(
                headlineContent = { Text(text = stringResource(type.labelRes())) },
                leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                colors = transparentListItem(),
                modifier = Modifier.toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    onValueChange = { onEvent(SettingsEvent.NotificationTypeToggled(type, it)) },
                ),
            )
        }
        LastCheckRow(lastCheckAt = state.lastCheckAt, now = now)
        if (state.batteryOptimized) BatterySavingHint(onEvent)
    }
}

/** «Last check: 5m ago»: по нему видно, запускает ли система фоновую проверку. */
@Composable
private fun LastCheckRow(lastCheckAt: Instant?, now: Instant) {
    val age = if (lastCheckAt == null) {
        stringResource(R.string.settings_notifications_never)
    } else {
        relativeTimeText(lastCheckAt, now)
    }
    Text(
        text = stringResource(R.string.settings_notifications_last_check, age),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Подсказка, когда экономия батареи может откладывать проверки: кнопка в системные настройки и советы по оболочкам. */
@Composable
private fun BatterySavingHint(onEvent: (SettingsEvent) -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(R.string.settings_battery_hint), style = MaterialTheme.typography.bodyMedium)
        BlStatsButton(
            text = stringResource(R.string.settings_battery_allow),
            onClick = { onEvent(SettingsEvent.OpenBatterySettings) },
        )
        Text(
            text = stringResource(R.string.settings_battery_manual),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Приложение под экономией батареи? Если ответа нет (нет сервиса), подсказку не показываем. */
internal fun Context.isBatteryOptimized(): Boolean {
    val power = getSystemService(PowerManager::class.java) ?: return false
    return !power.isIgnoringBatteryOptimizations(packageName)
}

/**
 * Открывает список оптимизации батареи. Без разрешения `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` и без прямого диалога:
 * Google Play такое разрешение ограничивает. Если в оболочке этого экрана нет, открываем сведения о приложении:
 * оттуда тоже доходят до настроек батареи.
 */
internal fun Context.openBatterySettings() {
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(list)
    } catch (_: ActivityNotFoundException) {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Нет и этого экрана: молча ничего не делаем, как при открытии настроек уведомлений.
        runCatching { startActivity(details) }
    }
}

/** Открывает системные настройки уведомлений приложения: после отказа разрешение возвращается только там. */
internal fun Context.openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }
}
