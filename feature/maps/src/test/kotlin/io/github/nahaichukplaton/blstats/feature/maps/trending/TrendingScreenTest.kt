package io.github.nahaichukplaton.blstats.feature.maps.trending

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class TrendingScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<TrendingEvent>()
    private var state by mutableStateOf(TrendingUiState())
    private var shapes by mutableStateOf(AllShapes.first())

    /** Двадцать карт «Song 1» … «Song 20». */
    private val maps = (1..20).map { index ->
        val sample = SampleData.beatMaps.first()
        val map = sample.copy(id = "m$index", info = sample.info.copy(name = "Song $index"))
        TrendingMap(map, plays = null, upvotes = null)
    }

    private fun loaded(vararg sections: Pair<TrendingKind, List<TrendingMap>>) = TrendingUiState(
        sections = TrendingKind.entries.associateWith { TrendingContent.Loaded(emptyList()) } +
            sections.associate { (kind, list) -> kind to TrendingContent.Loaded(list) },
    )

    /** [kinds] не загрузились, остальные подборки пустые. */
    private fun failed(kinds: Collection<TrendingKind>) =
        TrendingUiState(loaded().sections + kinds.associateWith { TrendingContent.Failed(DataError.Network) })

    private fun TrendingUiState.withToday(maps: List<TrendingMap>) =
        copy(sections = sections + (TrendingKind.Today to TrendingContent.Loaded(maps)))

    private fun show(initial: TrendingUiState, fontScale: Float = 1f) {
        state = initial
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    TrendingScreen(state = state, onEvent = { events += it }, modifier = Modifier.testTag("list"))
                }
            }
        }
    }

    private fun scrollTo(text: String) {
        val matcher = hasText(text)
        composeRule.onNodeWithTag("list").performScrollToNode(matcher or hasAnyDescendant(matcher))
    }

    private fun count(text: String, expected: Int) =
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).assertCountEquals(expected)

    @Test
    fun `lists go in the order of the site`() {
        show(loaded())

        val tops = Titles.map { top(it) }

        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `the same maps may be in every list`() {
        show(loaded(*TrendingKind.entries.map { it to maps }.toTypedArray()))

        Titles.forEach { title ->
            scrollTo(title)
            composeRule.onNodeWithText(title).assertIsDisplayed()
        }
        scrollTo(Titles.first())
        listOf("#1", "#2", "#3").forEach { place ->
            composeRule.onAllNodesWithText(place, useUnmergedTree = true)[0].assertIsDisplayed()
        }
        count("#4", 0)
    }

    @Test
    fun `show more opens the whole list in place`() {
        show(loaded(TrendingKind.Today to maps))
        count("Song 3", 1)
        count("Song 4", 0)

        composeRule.onNodeWithContentDescription("Show more: Top played today").performClick()
        assertEquals(listOf<TrendingEvent>(TrendingEvent.ExpandToggled(TrendingKind.Today)), events)

        composeRule.runOnIdle { state = state.copy(expanded = setOf(TrendingKind.Today)) }
        composeRule.onNodeWithText("Show less", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Show less: Top played today").assertIsDisplayed()
        scrollTo("Song 20")
        count("#20", 1)

        composeRule.runOnIdle { state = state.copy(expanded = emptySet()) }
        composeRule.waitForIdle()
        count("Song 4", 0)
    }

    @Test
    fun `short list has no button`() {
        show(loaded(TrendingKind.Today to maps.take(3)))

        count("Song 3", 1)
        count("Show more", 0)
    }

    @Test
    fun `caption names plays or upvotes and is absent without a number`() {
        val map = maps.first().map
        show(
            loaded(
                TrendingKind.Today to listOf(
                    TrendingMap(map, plays = 1234, upvotes = null),
                    TrendingMap(map, plays = 1, upvotes = null),
                    TrendingMap(map, plays = null, upvotes = null),
                ),
                TrendingKind.Week to listOf(
                    TrendingMap(map, plays = null, upvotes = 21),
                    TrendingMap(map, plays = null, upvotes = 1),
                ),
            ),
        )

        count("1,234 plays", 1)
        count("1 play", 1)
        scrollTo("1 upvote")
        count("21 upvotes", 1)
        count("1 upvote", 1)
        scrollTo("1,234 plays")
        composeRule.onAllNodesWithText("play", substring = true, useUnmergedTree = true)
            // Два заголовка «Top played …» и две подписи.
            .assertCountEquals(4)
    }

    @Test
    fun `map opens its page`() {
        show(loaded(TrendingKind.Today to maps))

        composeRule.onNodeWithText("Song 2").performClick()

        assertEquals(listOf<TrendingEvent>(TrendingEvent.OpenMap(maps[1].map)), events)
    }

    @Test
    fun `failed list has its own retry next to loaded and empty ones`() {
        show(failed(listOf(TrendingKind.Week)).withToday(maps.take(1)))

        composeRule.onNodeWithText("Song 1").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(listOf<TrendingEvent>(TrendingEvent.Retry(TrendingKind.Week)), events)
        scrollTo("Trending on BeatSaver")
        composeRule.onAllNodesWithText("No maps here right now.")[0].assertIsDisplayed()
    }

    @Test
    fun `no error is shown while the last list is still loading`() {
        val waiting = failed(TrendingKind.entries - TrendingKind.BeatSaver)
        show(waiting.copy(sections = waiting.sections + (TrendingKind.BeatSaver to TrendingContent.Loading)))

        count("Retry", 0)
        composeRule.onAllNodesWithContentDescription("Loading")[0].assertIsDisplayed()
    }

    @Test
    fun `one common error replaces everything when no list loaded`() {
        show(failed(TrendingKind.entries))

        count("Retry", 1)
        Titles.forEach { count(it, 0) }
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<TrendingEvent>(TrendingEvent.RetryAll), events)
    }

    @Test
    fun `lists stay where they are when they are loaded`() {
        val ranked = maps.map { it.copy(plays = 10) }
        show(TrendingUiState())
        composeRule.onAllNodesWithContentDescription("Loading")[0].assertIsDisplayed()
        val before = top("Top played this week")

        composeRule.runOnIdle { state = loaded(TrendingKind.Today to ranked) }
        composeRule.waitForIdle()

        assertEquals(before, top("Top played this week"), 1f)
    }

    private fun top(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with a large font`() = assertFits(fontScale = 2f)

    @Test
    @Config(qualifiers = "w851dp-h393dp")
    fun `nothing is cut in landscape`() = assertFits(fontScale = 1f)

    private fun assertFits(fontScale: Float) {
        val list = maps.take(4).map { it.copy(plays = 12_345) }
        val full = failed(listOf(TrendingKind.BeatSaver)).withToday(list)
        show(full, fontScale)
        AllShapes.forEach { next ->
            composeRule.runOnIdle {
                shapes = next
                state = full.withToday(list.take(1))
            }
            (Titles + listOf("#1", "12,345 plays", "Retry")).forEach {
                scrollTo(it)
                composeRule.assertNotCut(it)
            }
            composeRule.runOnIdle { state = full }
            scrollTo("Show more")
            composeRule.assertNotCut("Show more")
            composeRule.runOnIdle { state = failed(TrendingKind.entries) }
            composeRule.waitForIdle()
            composeRule.assertNotCut("Retry")
        }
    }

    private companion object {
        val Titles = listOf(
            "Top played today",
            "Top played this week",
            "Top voted this month",
            "Popular new maps",
            "Trending on BeatSaver",
        )
    }
}
