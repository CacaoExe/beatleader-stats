package io.github.nahaichukplaton.blstats.core.designsystem.component

import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BlStatsSortMenuTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var hostView: View? = null
    private val options = listOf("Alpha", "Beta", "Gamma")

    private fun setMenu(selected: String, onSelect: (String) -> Unit = {}) {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                BlStatsSortMenu(options = options, selected = selected, label = { it }, onSelect = onSelect)
            }
        }
    }

    @Test
    fun `chip shows the selected option`() {
        setMenu("Beta")

        composeRule.onNodeWithText("Sort by: Beta").assertExists()
    }

    @Test
    fun `choosing an option reports it and closes the menu`() {
        val calls = mutableListOf<String>()
        setMenu("Alpha") { calls += it }

        composeRule.onNodeWithText("Sort by: Alpha").performClick()
        composeRule.onNodeWithText("Gamma").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Gamma"), calls)
        composeRule.onNodeWithText("Gamma").assertDoesNotExist()
    }

    @Test
    fun `choosing the selected option again reports nothing`() {
        val calls = mutableListOf<String>()
        setMenu("Alpha") { calls += it }

        composeRule.onNodeWithText("Sort by: Alpha").performClick()
        composeRule.onNodeWithText("Alpha").assertIsSelected()
        composeRule.onNodeWithText("Alpha").performClick()

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `opening the menu takes focus away from a text field`() {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                var text by remember { mutableStateOf("") }
                hostView = LocalView.current
                // Robolectric стартует в режиме клавиатуры, где clearFocus возвращает фокус; на телефоне режим касаний.
                Column {
                    BasicTextField(value = text, onValueChange = { text = it }, modifier = Modifier.testTag("field"))
                    BlStatsSortMenu(options = options, selected = "Alpha", label = { it }, onSelect = {})
                }
            }
        }

        composeRule.runOnUiThread { enterTouchMode(hostView!!) }
        composeRule.onNodeWithTag("field").performClick()
        composeRule.onNodeWithTag("field").assertIsFocused()
        composeRule.onNodeWithText("Sort by: Alpha").performClick()

        composeRule.onNodeWithTag("field").assertIsNotFocused()
    }
}
