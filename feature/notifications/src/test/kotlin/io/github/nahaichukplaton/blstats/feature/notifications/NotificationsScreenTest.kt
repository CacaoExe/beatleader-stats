package io.github.nahaichukplaton.blstats.feature.notifications

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllPalettes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val ContrastOffset = 0.05f
private const val MinDotContrast = 3f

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
        fontScale: Float = 1f,
        onEvent: (NotificationsEvent) -> Unit = {},
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme { NotificationsScreen(state = state, onEvent = onEvent) }
            }
        }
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
    fun `day labels are headings for TalkBack`() {
        show()

        listOf("Today", "Yesterday", "Dec 1, 2026").forEach { composeRule.onNodeWithText(it).assert(isHeading()) }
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
        composeRule.onNodeWithText("Open settings").assertDoesNotExist()
    }

    @Test
    fun `empty history with notifications off hints at the settings`() {
        show(NotificationsUiState(isLoading = false, today = today, notificationsEnabled = false))

        composeRule.onNodeWithText("No notifications yet").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on notifications in Settings").assertIsDisplayed()
    }

    @Test
    fun `empty history with notifications off opens the settings`() {
        val events = mutableListOf<NotificationsEvent>()
        show(
            NotificationsUiState(isLoading = false, today = today, notificationsEnabled = false),
            onEvent = { events += it },
        )

        composeRule.onNodeWithText("Open settings").assertIsDisplayed().performClick()

        assertEquals(listOf<NotificationsEvent>(NotificationsEvent.OpenSettings), events)
    }

    @Test
    fun `a history that is not empty has no settings button`() {
        show(
            NotificationsUiState(
                isLoading = false,
                today = today,
                days = groupByDay(records, seen, ZoneOffset.UTC),
                notificationsEnabled = false,
            ),
        )

        composeRule.onNodeWithText("Open settings").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h320dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the empty history is not cut on a small screen with the largest font`() {
        show(
            NotificationsUiState(isLoading = false, today = today, notificationsEnabled = false),
            fontScale = 2f,
        )

        listOf("No notifications yet", "Turn on notifications in Settings", "Open settings").forEach(::assertNotCut)
    }

    private val pinTexts = listOf(
        "Pin your profile to get notifications",
        "Alerts come from the players you follow.",
        "Find a player",
    )

    private fun withoutProfile(days: List<DayGroup> = emptyList(), notificationsEnabled: Boolean = true) =
        NotificationsUiState(
            isLoading = false,
            today = today,
            days = days,
            notificationsEnabled = notificationsEnabled,
            profilePinned = false,
        )

    @Test
    fun `empty history without a profile offers to find a player`() {
        val events = mutableListOf<NotificationsEvent>()
        show(withoutProfile(), onEvent = { events += it })

        composeRule.onNodeWithText("No notifications yet").assertDoesNotExist()
        pinTexts.forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithText("Find a player").performClick()

        assertEquals(listOf<NotificationsEvent>(NotificationsEvent.FindPlayer), events)
    }

    @Test
    fun `a history without a profile has the hint above the list`() {
        val events = mutableListOf<NotificationsEvent>()
        show(withoutProfile(groupByDay(records, seen, ZoneOffset.UTC)), onEvent = { events += it })

        pinTexts.forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        val hintBottom = composeRule.onNodeWithText("Find a player").fetchSemanticsNode().boundsInRoot.bottom
        val listTop = composeRule.onNodeWithText("Today").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        assertTrue("$hintBottom is below $listTop", hintBottom <= listTop)
        composeRule.onNodeWithText("Find a player").performClick()

        assertEquals(listOf<NotificationsEvent>(NotificationsEvent.FindPlayer), events)
    }

    @Test
    fun `with notifications off a missing profile changes nothing`() {
        show(withoutProfile(notificationsEnabled = false))

        composeRule.onNodeWithText("Open settings").assertIsDisplayed()
        pinTexts.forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
    }

    @Test
    fun `a pinned profile has no hint above the list`() {
        show()

        pinTexts.forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
    }

    @Test
    @Config(qualifiers = "w320dp-h320dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the pin hint of an empty history is not cut on a small screen with the largest font`() {
        show(withoutProfile(), fontScale = 2f)

        pinTexts.forEach(::assertNotCut)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the pin hint above the list is not cut on a narrow screen with the largest font`() {
        show(withoutProfile(groupByDay(records, seen, ZoneOffset.UTC)), fontScale = 2f)

        pinTexts.forEach(::assertNotCut)
    }

    @Test
    fun `only a new row has the dot and TalkBack does not get it twice`() {
        show()

        composeRule.onAllNodesWithTag(NewDotTag, useUnmergedTree = true).assertCountEquals(1)
        val dot = composeRule.onNodeWithTag(NewDotTag, useUnmergedTree = true).fetchSemanticsNode()
        listOf(
            SemanticsProperties.Text,
            SemanticsProperties.ContentDescription,
            SemanticsProperties.StateDescription,
        ).forEach { assertFalse("the dot has ${it.name}", it in dot.config) }
        val card = composeRule.onNode(isNewItem).fetchSemanticsNode().boundsInRoot
        assertTrue("$dot is not at the top end of $card", dot.boundsInRoot.center.y < card.top + card.height / 3)
        assertTrue("$dot is not at the top end of $card", dot.boundsInRoot.center.x > card.right - card.width / 8)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a long text does not run under the dot`() {
        val name = "A very long map name that never fits into a single line of a narrow card"
        val long = listOf(record(3, Instant.parse("2026-12-10T10:00:00Z"), mapName = name))
        show(NotificationsUiState(isLoading = false, today = today, days = groupByDay(long, seen, ZoneOffset.UTC)))

        val dot = composeRule.onNodeWithTag(NewDotTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val text = composeRule.onNodeWithText(name, substring = true, useUnmergedTree = true).fetchSemanticsNode()
        assertTrue("$text is under $dot", text.boundsInRoot.right <= dot.left)
    }

    /** Точка лежит у правого края свечения, где фон карточки ярче всего. */
    @Test
    fun `the dot stands out on the card in every theme`() {
        AllPalettes.forEach { palette ->
            listOf(palette.cardGlowEnd, Color.Black).forEach { background ->
                val lighter = palette.colorScheme.primary.luminance() + ContrastOffset
                val ratio = lighter / (background.luminance() + ContrastOffset)
                assertTrue("${palette.colorScheme.primary} on $background: $ratio", ratio >= MinDotContrast)
            }
        }
    }

    /** Текст целиком внутри своего узла и без многоточия. */
    private fun assertNotCut(text: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).performScrollTo()
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        val semantics = node.fetchSemanticsNode()
        semantics.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        assertFalse("'$text' has more lines than allowed", layout.multiParagraph.didExceedMaxLines)
        assertFalse("'$text' ends with an ellipsis", layout.isLineEllipsized(layout.lineCount - 1))
        val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
        assertTrue("'$text' is wider than its node: $widest", widest <= semantics.size.width + 1f)
        assertTrue("'$text' is cut", semantics.size.height >= layout.multiParagraph.height.toInt())
        // Обрезка родителями: видимая часть узла не меньше самого узла.
        assertEquals("'$text' is clipped", semantics.size.height.toFloat(), semantics.boundsInRoot.height, 1f)
    }

    @Test
    fun `nothing is shown while loading`() {
        show(NotificationsUiState(isLoading = true))

        composeRule.onAllNodesWithText("No notifications yet").assertCountEquals(0)
    }
}
