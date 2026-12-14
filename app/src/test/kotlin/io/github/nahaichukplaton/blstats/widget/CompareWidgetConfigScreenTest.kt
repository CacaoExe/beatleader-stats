package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

private const val NO_PIN_NOTE =
    "Nothing is pinned in Compare yet, so the preview shows an example. The widget follows the pinned pair."

@RunWith(RobolectricTestRunner::class)
class CompareWidgetConfigScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val probe = PreviewProbe()
    private val ready = CompareWidgetState.Ready(
        a = ComparePlayer("1", "Alice", "9,120.50", "#8,450"),
        b = ComparePlayer("2", "Bob", "8,800.10", "#9,001"),
        ppDifference = WidgetChange("+320.40", WidgetTrend.Up, "320.40"),
        leader = CompareSide.A,
        wins = "23 : 17",
        opponentId = "2",
        meId = "1",
        lastScore = null,
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val large = WidgetPreviewChoice.Preset(WidgetPreviewSize.Large)
    private val events = mutableListOf<CompareWidgetConfigEvent>()

    private fun setScreen(
        initial: CompareWidgetConfig = CompareWidgetConfig(),
        state: CompareWidgetState = ready,
        isSaving: Boolean = false,
    ) {
        composeRule.setContent {
            var config by remember { mutableStateOf(initial) }
            var choice by remember { mutableStateOf<WidgetPreviewChoice>(large) }
            val host = LocalView.current
            SideEffect { probe.host = host }
            BlStatsTheme {
                CompareWidgetConfigScreen(
                    state = CompareWidgetConfigUiState(
                        config = config,
                        previewChoice = choice,
                        previewSize = (choice as WidgetPreviewChoice.Preset).size.size,
                        state = state,
                        isSaving = isSaving,
                        // Как ViewModel: модель превью пересобирается вместе с настройкой.
                        previewModel = remember(config) { compareModel(context, state, config) },
                    ),
                    onEvent = { event ->
                        events += event
                        when (event) {
                            is CompareWidgetConfigEvent.ConfigChanged -> config = event.config
                            is CompareWidgetConfigEvent.PreviewSizeSelected -> choice = event.choice
                            else -> Unit
                        }
                    },
                )
            }
        }
    }

    /** Превью собирается Glance вне главного потока: ждём, пока в нём появится (или пропадёт) нужный текст. */
    private fun awaitPreview(what: String, condition: (List<String>) -> Boolean) =
        composeRule.awaitPreview(probe, what, condition)

    @Test
    fun `the preview shows the pinned pair`() {
        setScreen()

        awaitPreview("shows the pair") { "Alice" in it && "Bob" in it && "23 : 17" in it }
    }

    @Test
    fun `switching the wins off removes them from the preview and reaches the config`() {
        setScreen()
        awaitPreview("shows the wins") { "23 : 17" in it }

        composeRule.onNodeWithText("Wins on shared maps").performScrollTo().performClick()

        awaitPreview("drops the wins") { "23 : 17" !in it }
        val changed = events.filterIsInstance<CompareWidgetConfigEvent.ConfigChanged>().single()
        assertEquals(false, changed.config.showWins)
    }

    @Test
    fun `every option has its own toggle with the right initial state`() {
        setScreen(CompareWidgetConfig(showRanks = false))

        composeRule.onNode(isToggleable() and hasText("Ranks")).performScrollTo().assertIsOff()
        composeRule.onNode(isToggleable() and hasText("Names")).performScrollTo().assertIsOn()
        composeRule.onNode(isToggleable() and hasText("Weekly PP change")).performScrollTo().assertIsOn()
    }

    @Test
    fun `nothing pinned explains that the preview is an example`() {
        setScreen(state = CompareWidgetState.NoPin)

        awaitPreview("prompts to pin") { "Pin a comparison in Compare" in it }
        composeRule.onNodeWithText(NO_PIN_NOTE).performScrollTo().assertExists()
    }

    @Test
    fun `done is disabled while the settings are being saved, cancel stays available`() {
        setScreen(isSaving = true)

        composeRule.onNodeWithText("Done").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsEnabled().performClick()
        assertEquals(listOf<CompareWidgetConfigEvent>(CompareWidgetConfigEvent.Cancel), events)
    }

    @Test
    fun `done and cancel send their events and the tap action is selectable`() {
        setScreen()

        composeRule.onNodeWithText("Open the comparison").performScrollTo().performClick()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        val tap = events.filterIsInstance<CompareWidgetConfigEvent.ConfigChanged>().last().config.tapAction
        assertEquals(CompareTapAction.OpenComparison, tap)
        assertTrue(CompareWidgetConfigEvent.Done in events && CompareWidgetConfigEvent.Cancel in events)
    }
}
