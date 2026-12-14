package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotificationsBellTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(hasUnread: Boolean, onClick: () -> Unit = {}) {
        composeRule.setContent { BlStatsTheme { NotificationsBell(hasUnread = hasUnread, onClick = onClick) } }
    }

    @Test
    fun `without unread items there is no dot and the plain description`() {
        show(hasUnread = false)

        composeRule.onNodeWithTag(UnreadDotTag, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Notifications").assertExists()
    }

    @Test
    fun `with unread items the dot shows and the description says new`() {
        show(hasUnread = true)

        composeRule.onNodeWithTag(UnreadDotTag, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("Notifications, new").assertExists()
    }

    @Test
    fun `clicking the bell calls back`() {
        var clicks = 0
        show(hasUnread = false, onClick = { clicks++ })

        composeRule.onNodeWithContentDescription("Notifications").performClick()

        assertEquals(1, clicks)
    }
}
