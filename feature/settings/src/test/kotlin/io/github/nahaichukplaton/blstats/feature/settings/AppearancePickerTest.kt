package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppearancePickerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val options = listOf("One", "Two", "Three", "Four", "Five")

    private fun show(selected: String, fontScale: Float = 1f, widthDp: Int = 360, onSelect: (String) -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                AppearancePicker(
                    modifier = Modifier.requiredWidth(widthDp.dp),
                    options = options,
                    selected = selected,
                    label = { it },
                    onSelect = onSelect,
                    preview = { Text(text = "preview $it") },
                )
            }
        }
    }

    private fun top(label: String) = composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `tapping an option selects it`() {
        val picked = mutableListOf<String>()
        show(selected = "One", onSelect = { picked += it })

        composeRule.onNodeWithText("Three").performClick()

        assertEquals(listOf("Three"), picked)
    }

    @Test
    fun `selected option is marked selected for accessibility`() {
        show(selected = "Two", onSelect = {})

        composeRule.onNodeWithText("Two").assertIsSelected()
    }

    @Test
    fun `selected tile reports selected, others do not`() {
        show(selected = "Two", onSelect = {})

        composeRule.onNodeWithText("Two").assertIsSelected()
        composeRule.onNodeWithText("One").assertIsNotSelected()
        composeRule.onNodeWithText("Three").assertIsNotSelected()
    }

    @Test
    fun `selected fill is a light tint of the accent`() {
        val accent = Color(0xFF123456)

        val fill = selectedTileFill(accent)

        assertEquals(0.15f, fill.alpha, 0.001f)
        assertEquals(accent.copy(alpha = 1f), fill.copy(alpha = 1f))
    }

    @Test
    fun `tapping the selected option again does nothing`() {
        val picked = mutableListOf<String>()
        show(selected = "Two", onSelect = { picked += it })

        composeRule.onNodeWithText("Two").performClick()

        assertEquals(emptyList<String>(), picked)
    }

    @Test
    fun `normal font keeps four columns`() {
        show(selected = "One", fontScale = 1f, onSelect = {})

        assertEquals(top("One"), top("Four"), 0.5f)
        assertTrue(top("Five") > top("One"))
    }

    @Test
    fun `narrow container uses two columns even at normal font`() {
        show(selected = "One", fontScale = 1f, widthDp = 300, onSelect = {})

        assertEquals(top("One"), top("Two"), 0.5f)
        assertTrue(top("Three") > top("One"))
    }

    @Test
    fun `four columns fit at a fractional density`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 3.75f, fontScale = 1f)) {
                AppearancePicker(
                    modifier = Modifier.requiredWidth(352.dp),
                    options = options.take(4),
                    selected = "One",
                    label = { it },
                    onSelect = {},
                    preview = { Text(text = "preview $it") },
                )
            }
        }

        val three = composeRule.onNodeWithText("Three").fetchSemanticsNode().positionInRoot
        val four = composeRule.onNodeWithText("Four").fetchSemanticsNode().positionInRoot
        assertTrue("Four wrapped to the left of Three: $four", four.x > three.x)
        assertEquals(top("One"), four.y, 0.5f)
    }

    @Test
    fun `large font uses two columns`() {
        show(selected = "One", fontScale = 2f, onSelect = {})

        assertEquals(top("One"), top("Two"), 0.5f)
        assertTrue(top("Three") > top("One"))
    }
}
