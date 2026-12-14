package io.github.nahaichukplaton.blstats.feature.notifications

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class NotificationsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 10)
    private val seen = Instant.parse("2026-12-10T09:00:00Z")
    private val records = listOf(
        record(3, Instant.parse("2026-12-10T10:00:00Z"), mapName = "Fresh Map"),
        record(
            2,
            Instant.parse("2026-12-09T10:00:00Z"),
            NotificationType.BeatenScore,
            "Beaten Map",
            mineAccuracy = 0.95,
        ),
        record(1, Instant.parse("2026-12-01T10:00:00Z"), NotificationType.TopPpPlay, "Old Map"),
    )

    private fun show(
        state: NotificationsUiState = NotificationsUiState(
            isLoading = false,
            today = today,
            days = groupByDay(records, seen, ZoneOffset.UTC),
        ),
        onEvent: (NotificationsEvent) -> Unit = {},
    ) {
        composeRule.setContent { BlStatsTheme { NotificationsScreen(state = state, onEvent = onEvent) } }
    }

    private val isNewItem = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "New")

    @Test
    fun `days are labelled Today, Yesterday and by date`() {
        show()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Yesterday").assertIsDisplayed()
        composeRule.onNodeWithText("Dec 1, 2026").assertIsDisplayed()
    }

    @Test
    fun `rows show the title by type and the beaten score`() {
        show()

        composeRule.onNodeWithText("New score").assertIsDisplayed()
        composeRule.onNodeWithText("Beat your score").assertIsDisplayed()
        composeRule.onNodeWithText("Top PP play").assertIsDisplayed()
        composeRule.onNodeWithText("Your 95.00%").assertIsDisplayed()
        composeRule.onNodeWithText("Fresh Map · Expert+").assertIsDisplayed()
    }

    @Test
    fun `only the items newer than the previous visit are marked new`() {
        show()

        composeRule.onAllNodes(isNewItem).assertCountEquals(1)
        composeRule.onNode(isNewItem).assert(hasText("Fresh Map", substring = true))
    }

    @Test
    fun `tapping a row opens its score`() {
        val events = mutableListOf<NotificationsEvent>()
        show(onEvent = { events += it })

        composeRule.onNodeWithText("Fresh Map", substring = true).performClick()

        assertEquals(listOf<NotificationsEvent>(NotificationsEvent.OpenScore(103)), events)
    }

    @Test
    fun `the confirmation dialog confirms or cancels`() {
        val events = mutableListOf<NotificationsEvent>()
        show(
            NotificationsUiState(
                isLoading = false,
                today = today,
                days = groupByDay(records, seen, ZoneOffset.UTC),
                confirmingClear = true,
            ),
            onEvent = { events += it },
        )

        composeRule.onNodeWithText("Clear all notifications?").assertIsDisplayed()
        composeRule.onNodeWithText("This can't be undone.").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Clear", substring = false).performClick()

        assertEquals(
            listOf(NotificationsEvent.ClearAllDismissed, NotificationsEvent.ClearAllConfirmed),
            events,
        )
    }

    @Test
    fun `empty history shows the empty state`() {
        show(NotificationsUiState(isLoading = false, today = today, notificationsEnabled = true))

        composeRule.onNodeWithText("No notifications yet").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on notifications in Settings").assertDoesNotExist()
    }

    @Test
    fun `empty history with notifications off hints at the settings`() {
        show(NotificationsUiState(isLoading = false, today = today, notificationsEnabled = false))

        composeRule.onNodeWithText("No notifications yet").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on notifications in Settings").assertIsDisplayed()
    }

    @Test
    fun `nothing is shown while loading`() {
        show(NotificationsUiState(isLoading = true))

        composeRule.onAllNodesWithText("No notifications yet").assertCountEquals(0)
    }
}
