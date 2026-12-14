package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class NotificationsSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<SettingsEvent>()

    private val now = Instant.parse("2026-12-07T12:00:00Z")

    private fun show(state: SettingsUiState) {
        composeRule.setContent {
            Column { NotificationsSection(state = state, now = now, onEvent = { events += it }) }
        }
    }

    @Test
    fun `checkboxes are hidden while the master switch is off`() {
        show(SettingsUiState())

        composeRule.onNodeWithText("Notifications").assertIsOff()
        composeRule.onNodeWithText("Someone beat your score").assertDoesNotExist()
    }

    @Test
    fun `the master switch sends a toggle event`() {
        show(SettingsUiState())

        composeRule.onNodeWithText("Notifications").performClick()

        assertEquals(listOf<SettingsEvent>(SettingsEvent.NotificationsToggled(true)), events)
    }

    @Test
    fun `with the master switch on every type is checked and can be switched off`() {
        show(SettingsUiState(notifications = NotificationSettings(enabled = true)))

        composeRule.onNodeWithText("Notifications").assertIsOn()
        composeRule.onNodeWithText("New score from people you follow").assertIsOn()
        composeRule.onNodeWithText("New top PP play from people you follow").assertIsOn()

        composeRule.onNodeWithText("Someone beat your score").performClick()

        assertEquals(
            listOf<SettingsEvent>(SettingsEvent.NotificationTypeToggled(NotificationType.BeatenScore, false)),
            events,
        )
    }

    @Test
    fun `a denied permission shows the explanation and keeps the switch off`() {
        show(SettingsUiState(notificationPermissionDenied = true))

        composeRule.onNodeWithText("Notifications").assertIsOff()
        composeRule.onNodeWithText("Notifications are blocked", substring = true).assertExists()
    }

    @Test
    fun `a denied permission offers a way to the system settings`() {
        show(SettingsUiState(notificationPermissionDenied = true))

        composeRule.onNodeWithText("Open settings").performClick()

        assertEquals(listOf<SettingsEvent>(SettingsEvent.OpenNotificationSettings), events)
    }

    private val enabled = SettingsUiState(notifications = NotificationSettings(enabled = true))

    @Test
    fun `the last check says Never when there was none`() {
        show(enabled.copy(lastCheckAt = null))

        composeRule.onNodeWithText("Last check: Never").assertExists()
    }

    @Test
    fun `the last check is shown as a relative time`() {
        show(enabled.copy(lastCheckAt = now.minusSeconds(5 * 60 + 10)))

        composeRule.onNodeWithText("Last check: 5m ago").assertExists()
    }

    @Test
    fun `the last check grows older as the time passes`() {
        val clock = mutableStateOf(now.plusSeconds(5 * 60))
        composeRule.setContent {
            Column { NotificationsSection(enabled.copy(lastCheckAt = now), clock.value, onEvent = {}) }
        }
        composeRule.onNodeWithText("Last check: 5m ago").assertExists()

        clock.value = now.plusSeconds(3 * 3_600)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Last check: 3h ago").assertExists()
    }

    @Test
    fun `the last check is hidden while notifications are off`() {
        show(SettingsUiState(lastCheckAt = now))

        composeRule.onNodeWithText("Last check", substring = true).assertDoesNotExist()
    }

    @Test
    fun `battery saving shows the hint and the settings button`() {
        show(enabled.copy(batteryOptimized = true))

        composeRule.onNodeWithText("Battery saving can delay these alerts").assertExists()
        composeRule.onNodeWithText("Sleeping apps", substring = true).assertExists()
        composeRule.onNodeWithText("Allow background checks").performClick()

        assertEquals(listOf<SettingsEvent>(SettingsEvent.OpenBatterySettings), events)
    }

    @Test
    fun `without battery saving the hint is hidden`() {
        show(enabled.copy(batteryOptimized = false))

        composeRule.onNodeWithText("Battery saving can delay these alerts").assertDoesNotExist()
        composeRule.onNodeWithText("Allow background checks").assertDoesNotExist()
    }

    @Test
    fun `the battery hint is hidden while notifications are off`() {
        show(SettingsUiState(batteryOptimized = true))

        composeRule.onNodeWithText("Battery saving can delay these alerts").assertDoesNotExist()
    }

    @Test
    fun `without a denial there is no settings button`() {
        show(SettingsUiState())

        composeRule.onNodeWithText("Open settings").assertDoesNotExist()
    }
}
