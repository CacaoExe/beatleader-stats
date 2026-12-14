package io.github.nahaichukplaton.blstats.core.designsystem.component

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BlStatsSearchFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var hostView: View? = null

    private fun setField(query: String, onQueryChange: (String) -> Unit = {}) {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                hostView = LocalView.current
                BlStatsSearchField(query = query, onQueryChange = onQueryChange, placeholder = "Search")
            }
        }
    }

    @Test
    fun `clear button empties the query`() {
        val calls = mutableListOf<String>()
        setField("love") { calls += it }

        composeRule.onNodeWithContentDescription("Clear").performClick()

        assertEquals(listOf(""), calls)
    }

    @Test
    fun `clear button is hidden while the query is empty`() {
        setField("")

        composeRule.onAllNodesWithContentDescription("Clear").assertCountEquals(0)
    }

    @Test
    fun `search action calls onSearch`() {
        var searched = 0
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                BlStatsSearchField(
                    query = "love",
                    onQueryChange = {},
                    placeholder = "Search",
                    onSearch = { searched++ },
                )
            }
        }

        composeRule.onNodeWithText("love").performImeAction()

        assertEquals(1, searched)
    }

    @Test
    fun `search action takes focus away from the field`() {
        setField("love")
        composeRule.runOnUiThread { enterTouchMode(hostView!!) }

        composeRule.onNodeWithText("love").performClick()
        composeRule.onNodeWithText("love").assertIsFocused()
        composeRule.onNodeWithText("love").performImeAction()

        composeRule.onNodeWithText("love").assertIsNotFocused()
    }
}
