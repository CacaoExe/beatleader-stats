package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<SettingsEvent>()

    private fun show(state: SettingsUiState) {
        composeRule.setContent {
            Column { WidgetSection(state = state, onEvent = { events += it }) }
        }
    }

    @Test
    fun `the button sends the add event and the manual hint shows under it`() {
        show(SettingsUiState(widgetPinSupported = true))

        composeRule.onNodeWithText("Show your profile", substring = true).assertExists()
        composeRule.onNodeWithText("long-press your home screen", substring = true).assertExists()
        composeRule.onNodeWithText("Add to home screen").performClick()

        assertEquals(listOf<SettingsEvent>(SettingsEvent.AddWidget), events)
    }

    @Test
    fun `the compare button sends its own event next to the profile button`() {
        show(SettingsUiState(widgetPinSupported = true))

        composeRule.onNodeWithText("Add to home screen").assertExists()
        composeRule.onNodeWithText("Add compare widget").performClick()

        assertEquals(listOf<SettingsEvent>(SettingsEvent.AddCompareWidget), events)
    }

    @Test
    fun `without pin support the button is hidden and a hint shows`() {
        show(SettingsUiState(widgetPinSupported = false))

        composeRule.onNodeWithText("Add to home screen").assertDoesNotExist()
        composeRule.onNodeWithText("Add compare widget").assertDoesNotExist()
        composeRule.onNodeWithText("long-press your home screen", substring = true).assertExists()
    }

    @Test
    fun `a refused pin request keeps the button and shows the failure notice`() {
        show(SettingsUiState(widgetPinSupported = true, widgetPinFailed = true))

        composeRule.onNodeWithText("Add compare widget").assertExists()
        composeRule.onNodeWithText("Add to home screen").assertExists()
        composeRule.onNodeWithText("Could not add the widget", substring = true).assertExists()
        composeRule.onNodeWithText("long-press your home screen", substring = true).assertExists()
    }

    @Test
    fun `no failure notice before the first tap`() {
        show(SettingsUiState(widgetPinSupported = true))

        composeRule.onNodeWithText("Could not add the widget", substring = true).assertDoesNotExist()
    }
}
