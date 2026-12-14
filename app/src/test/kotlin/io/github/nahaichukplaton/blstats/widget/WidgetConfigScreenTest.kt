package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class WidgetConfigScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val probe = PreviewProbe()
    private val profile = WidgetState.Profile(
        name = "Alice",
        pp = "9,120.50",
        rank = "#8,450",
        ppChange = WidgetChange("+70.50", WidgetTrend.Up, "70.50"),
        rankChange = WidgetChange("+150", WidgetTrend.Up, "150"),
        country = "UA #210",
        skills = SkillValues(acc = 6100.0, tech = 820.0, pass = 2200.0),
        lastScore = WidgetLastScore(1, "Some Song", null, "96.42%", "312.40"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )

    private val events = mutableListOf<WidgetConfigEvent>()

    private val currentSize = DpSize(196.dp, 93.dp)

    /** Держит состояние так же, как это делает ViewModel: событие меняет настройку, экран перерисовывается. */
    private fun setScreen(
        initial: WidgetConfig = WidgetConfig(),
        size: DpSize = WidgetPreviewSize.Large.size,
        choices: List<WidgetPreviewChoice> = WidgetPreviewChoice.presets,
        isSaving: Boolean = false,
    ) {
        composeRule.setContent {
            var config by remember { mutableStateOf(initial) }
            var previewSize by remember { mutableStateOf(size) }
            var choice by remember { mutableStateOf(choices.first()) }
            val host = LocalView.current
            SideEffect { probe.host = host }
            BlStatsTheme {
                WidgetConfigScreen(
                    state = WidgetConfigUiState(
                        config = config,
                        previewChoices = choices,
                        previewChoice = choice,
                        previewSize = previewSize,
                        profile = profile,
                        isSaving = isSaving,
                        // Как ViewModel: модель превью пересобирается вместе с настройкой.
                        previewModel = remember(config) { profileModel(context, profile, config) },
                    ),
                    onEvent = { event ->
                        events += event
                        when (event) {
                            is WidgetConfigEvent.ConfigChanged -> config = event.config
                            is WidgetConfigEvent.PreviewSizeSelected -> {
                                choice = event.choice
                                previewSize = when (val selected = event.choice) {
                                    WidgetPreviewChoice.Current -> currentSize
                                    is WidgetPreviewChoice.Preset -> selected.size.size
                                }
                            }
                            else -> Unit
                        }
                    },
                )
            }
        }
    }

    private fun toggleRow(label: String) = composeRule.onNode(isToggleable() and hasText(label))

    /** Превью собирается Glance вне главного потока: ждём, пока в нём появится (или пропадёт) нужный текст. */
    private fun awaitPreview(what: String, condition: (List<String>) -> Boolean) =
        composeRule.awaitPreview(probe, what, condition)

    @Test
    fun `the preview shows the profile with the default toggles`() {
        setScreen()

        awaitPreview("shows the profile") { "Alice" in it && "UA #210" in it && "Updated 5m ago" in it }
        assertFalse("Some Song" in probe.texts())
    }

    @Test
    fun `switching the country off removes it from the preview`() {
        setScreen()
        awaitPreview("shows the country") { "UA #210" in it }

        composeRule.onNodeWithText("Country and country rank").performScrollTo().performClick()

        awaitPreview("drops the country") { "UA #210" !in it }
        assertTrue("Alice" in probe.texts())
    }

    @Test
    fun `switching the last score on adds it to the large preview`() {
        setScreen()

        composeRule.onNodeWithText("Last score").performScrollTo().performClick()

        awaitPreview("shows the last score") { "Some Song" in it }
    }

    @Test
    fun `a narrow size preview does not have room for the last score`() {
        setScreen(WidgetConfig(showLastScore = true))

        awaitPreview("shows the last score") { "Some Song" in it }
        composeRule.onNodeWithText("Narrow (2x1)").performClick()

        awaitPreview("drops the last score") { "Some Song" !in it }
    }

    @Test
    fun `stacked arrangement and the name toggle reach the config`() {
        setScreen()
        awaitPreview("shows the name") { "Alice" in it }

        composeRule.onNodeWithText("Stacked").performScrollTo().performClick()
        composeRule.onNodeWithText("Name").performScrollTo().performClick()

        val last = events.filterIsInstance<WidgetConfigEvent.ConfigChanged>().last().config
        assertEquals(WidgetArrangement.Stacked, last.arrangement)
        assertEquals(false, last.showName)
        awaitPreview("drops the name") { "Alice" !in it }
    }

    @Test
    fun `the text colour option is only offered on the transparent background`() {
        setScreen()

        composeRule.onAllNodesWithText("Dark text").assertCountEquals(0)

        composeRule.onNodeWithText("Transparent").performScrollTo().performClick()
        composeRule.onNodeWithText("Dark text").performScrollTo().performClick()

        val last = events.filterIsInstance<WidgetConfigEvent.ConfigChanged>().last().config
        assertEquals(WidgetBackground.Transparent, last.background)
        assertEquals(WidgetTransparentText.Dark, last.transparentText)
    }

    @Test
    fun `done and cancel are reported`() {
        setScreen()

        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        assertEquals(listOf(WidgetConfigEvent.Done, WidgetConfigEvent.Cancel), events)
    }

    @Test
    fun `done is disabled while the settings are being saved, cancel stays available`() {
        setScreen(isSaving = true)

        composeRule.onNodeWithText("Done").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsEnabled().performClick()
        assertEquals(listOf(WidgetConfigEvent.Cancel), events)
    }

    @Test
    fun `the opacity slider has a label and reads its value in percent`() {
        setScreen(WidgetConfig(backgroundOpacity = 0.4f))

        composeRule.onNodeWithContentDescription("Background opacity")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "40%"))
        // Видимый текст не читается отдельно, иначе TalkBack повторил бы подпись.
        composeRule.onAllNodesWithText("Background opacity 40%").assertCountEquals(0)
    }

    @Test
    fun `every switch row is one toggleable at least 48dp tall`() {
        setScreen(WidgetConfig(showName = true, showLastScore = false))
        val labels = listOf(
            "Avatar",
            "Name",
            "Country and country rank",
            "Last score",
        )

        labels.forEach { label ->
            composeRule.onNodeWithText(label).performScrollTo().assertIsToggleable().assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun `a tap anywhere on the row flips the switch`() {
        setScreen(WidgetConfig(showName = true, showLastScore = false))

        composeRule.onNodeWithText("Name").performScrollTo().assertIsOn().performClick().assertIsOff()
        composeRule.onNodeWithText("Last score").performScrollTo().assertIsOff().performClick().assertIsOn()
    }

    @Test
    fun `the warning names the rows that do not fit and each toggle says so`() {
        setScreen(
            WidgetConfig(showSkillTriangle = true, showLastScore = true),
            size = WidgetPreviewSize.Medium.size,
        )

        composeRule.onNodeWithText("Skill triangle, Last score", substring = true).performScrollTo().assertExists()
        toggleRow("Last score").performScrollTo().assert(hasText("Hidden at this size"))
        toggleRow("Skill triangle").performScrollTo().assert(hasText("Hidden at this size"))
        toggleRow("Name").performScrollTo().assert(!hasText("Hidden at this size"))
        composeRule.onAllNodesWithText("Hidden at this size").assertCountEquals(2)
    }

    @Test
    fun `a hidden toggle stays enabled and can still be switched`() {
        setScreen(WidgetConfig(showLastScore = true), size = WidgetPreviewSize.Medium.size)

        toggleRow("Last score").performScrollTo().assertIsOn().performClick().assertIsOff()

        composeRule.onAllNodesWithText("Hidden at this size").assertCountEquals(0)
    }

    @Test
    fun `no warning when everything fits`() {
        setScreen(WidgetConfig(showSkillTriangle = true, showLastScore = true))

        composeRule.onAllNodesWithText("Not enough room", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Hidden at this size").assertCountEquals(0)
    }

    @Test
    fun `rows without data get no warning`() {
        // Профиль без данных страны: строка скрыта из-за данных, а не размера.
        composeRule.setContent {
            BlStatsTheme {
                WidgetConfigScreen(
                    state = WidgetConfigUiState(
                        config = WidgetConfig(),
                        previewSize = WidgetPreviewSize.Large.size,
                        profile = profile.copy(country = null),
                    ),
                    onEvent = {},
                )
            }
        }

        composeRule.onAllNodesWithText("Hidden at this size").assertCountEquals(0)
    }

    @Test
    fun `the stacked values warning follows the direction of the change`() {
        setScreen(
            WidgetConfig(arrangement = WidgetArrangement.Stacked, textSize = WidgetTextSize.Large),
            size = DpSize(270.dp, 100.dp),
        )
        composeRule.onNodeWithText("PP and rank are shown side by side", substring = true).performScrollTo()
            .assertExists()
    }

    @Test
    fun `side by side values that stack are worded the other way round`() {
        setScreen(WidgetConfig(), size = DpSize(150.dp, 200.dp))

        composeRule.onNodeWithText("PP and rank are stacked", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun `a new widget offers only presets and an existing one offers its current size first`() {
        setScreen()
        composeRule.onAllNodesWithText("Current size").assertCountEquals(0)
        composeRule.onNodeWithText("Wide (4x1)").assertExists()
    }

    @Test
    fun `the current size chip is shown for an existing widget and chips report the choice`() {
        setScreen(choices = listOf(WidgetPreviewChoice.Current) + WidgetPreviewChoice.presets)

        composeRule.onNodeWithText("Current size").assertExists()
        composeRule.onNodeWithText("Narrow (2x1)").performClick()

        assertEquals(
            WidgetConfigEvent.PreviewSizeSelected(WidgetPreviewChoice.Preset(WidgetPreviewSize.Narrow)),
            events.last(),
        )
    }

    @Test
    fun `a switched off toggle that would fit says so`() {
        setScreen(WidgetConfig(showSkillTriangle = false))

        toggleRow("Skill triangle").performScrollTo().assert(hasText("Fits at this size"))
        toggleRow("Name").performScrollTo().assert(!hasText("Fits at this size"))
    }

    @Test
    fun `a switched on toggle never says it fits`() {
        setScreen(WidgetConfig(showSkillTriangle = true))

        toggleRow("Skill triangle").performScrollTo().assert(!hasText("Fits at this size"))
    }

    @Test
    fun `nothing fits on a tiny size`() {
        setScreen(WidgetConfig(showSkillTriangle = false), size = WidgetPreviewSize.Small.size)

        composeRule.onAllNodesWithText("Fits at this size").assertCountEquals(0)
    }

    @Test
    fun `the rank beside the name is explained`() {
        setScreen(WidgetConfig(), size = DpSize(150.dp, 78.dp))

        composeRule.onNodeWithText("The rank is shown next to the name", substring = true).performScrollTo()
            .assertExists()
    }

    @Test
    fun `the tiny preview shows the bare number and reads the unit aloud`() {
        setScreen(WidgetConfig(), size = WidgetPreviewSize.Small.size)

        awaitPreview("shows the bare number") { "9,120.50" in it }
        val described = probe.frame()!!.textViews().filter { it.contentDescription == "9,120.50 pp" }
        assertEquals(listOf("9,120.50"), described.map { it.text.toString() })
    }

    @Test
    fun `the preview cuts the stats line to the accuracy when the pp does not fit`() {
        setScreen(WidgetConfig(showLastScore = true), size = DpSize(150.dp, 262.dp))

        awaitPreview("shows the accuracy") { "96.42%" in it }
        assertFalse("96.42% · 312.40 pp" in probe.texts())
    }
}
