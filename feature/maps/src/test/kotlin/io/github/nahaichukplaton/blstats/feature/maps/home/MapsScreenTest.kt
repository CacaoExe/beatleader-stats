package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val Texts = listOf(
    "Ranked",
    "Trending",
    "Curated",
    "All maps",
    "Events",
    "Playlists",
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class MapsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<MapsEvent>()
    private var shapes by mutableStateOf(AllShapes.first())
    private val covers = MapsUiState(MapsCard.entries.associateWith { listOf("a", "b", "c") })

    private fun show(state: MapsUiState = MapsUiState(), fontScale: Float = 1f) = composeRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            BlStatsTheme(shapes = shapes) { MapsScreen(state = state, onEvent = { events += it }) }
        }
    }

    private fun tile(title: String) = composeRule.onNode(hasClickAction() and hasText(title))

    @Test
    fun `every tile opens its section without covers too`() {
        show()
        composeRule.onAllNodesWithTag(CoversTag, useUnmergedTree = true).assertCountEquals(0)

        listOf("Ranked", "Trending", "Curated", "All maps", "Events", "Playlists").forEach {
            tile(it).performScrollTo().performClick()
        }

        assertEquals(
            listOf(
                MapsEvent.OpenCard(MapsCard.Ranked),
                MapsEvent.OpenCard(MapsCard.Trending),
                MapsEvent.OpenCard(MapsCard.Curated),
                MapsEvent.OpenAllMaps,
                MapsEvent.OpenEvents,
                MapsEvent.OpenPlaylists,
            ),
            events,
        )
    }

    @Test
    fun `a section card shows only its name`() {
        show(covers)

        listOf("Ranked", "Trending", "Curated").forEach { title ->
            val texts = tile(title).fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
            assertEquals(listOf(title), texts)
        }
    }

    @Test
    fun `covers do not change the size of a card`() {
        var state by mutableStateOf(MapsUiState())
        composeRule.setContent { BlStatsTheme { MapsScreen(state = state, onEvent = {}) } }
        val before = tile("Ranked").getBoundsInRoot()

        composeRule.runOnIdle { state = covers }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag(CoversTag, useUnmergedTree = true).assertCountEquals(3)
        assertEquals(before, tile("Ranked").getBoundsInRoot())
    }

    @Test
    fun `small tiles stand in one row on a phone`() {
        show()

        val tops = listOf("All maps", "Events", "Playlists").map { tile(it).getBoundsInRoot().top }
        assertEquals(1, tops.toSet().size)
        Texts.forEach { composeRule.assertNotCut(it) }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with any font size and shape`() {
        var fontScale by mutableStateOf(1f)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) { MapsScreen(state = covers, onEvent = {}) }
            }
        }
        listOf(1f, 1.3f, 2f).forEach { scale ->
            AllShapes.forEach { next ->
                composeRule.runOnIdle {
                    fontScale = scale
                    shapes = next
                }
                Texts.forEach { composeRule.assertNotCut(it) }
            }
        }
        assertTrue(tile("Events").getBoundsInRoot().top > tile("All maps").getBoundsInRoot().top)
    }
}
