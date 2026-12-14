package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.DuskPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import java.time.Instant

@Composable
private fun SettingsPreview(
    state: SettingsUiState,
    palette: BlStatsPalette = SaberPalette,
    shapes: BlStatsShapes = SkewedShapes,
) {
    BlStatsTheme(palette = palette, shapes = shapes) {
        Surface {
            SettingsScreen(state = state, versionName = "0.1.0", onEvent = {})
        }
    }
}

@Preview(name = "Defaults", heightDp = 1100)
@Composable
private fun SettingsDefaultsPreview() {
    SettingsPreview(SettingsUiState(cache = CacheState.Ready(sizeBytes = 12_400_000)))
}

@Preview(name = "Chosen, clearing", heightDp = 1100)
@Composable
private fun SettingsChosenPreview() {
    SettingsPreview(
        SettingsUiState(
            theme = ThemeChoice.Dusk,
            buttonShape = ButtonShapeChoice.Rounded,
            cache = CacheState.Clearing,
        ),
        palette = DuskPalette,
        shapes = RoundedShapes,
    )
}

@Preview(name = "Notifications, battery saving", heightDp = 1500)
@Composable
private fun SettingsBatterySavingPreview() {
    SettingsPreview(
        SettingsUiState(
            cache = CacheState.Ready(sizeBytes = 12_400_000),
            notifications = NotificationSettings(enabled = true),
            lastCheckAt = Instant.now().minusSeconds(3 * 3_600),
            batteryOptimized = true,
        ),
    )
}

@Preview(name = "Large font", heightDp = 1400, fontScale = 2f)
@Preview(name = "360 dp, font 1.0", widthDp = 360, heightDp = 1200, fontScale = 1.0f)
@Preview(name = "360 dp, font 1.3", widthDp = 360, heightDp = 1400, fontScale = 1.3f)
@Composable
private fun SettingsFontAndWidthPreview() {
    SettingsPreview(SettingsUiState(cache = CacheState.Ready(sizeBytes = 12_400_000)))
}
