package io.github.nahaichukplaton.blstats.feature.maps.map

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class MapScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<MapEvent>()
    private var shapes by mutableStateOf(AllShapes.first())

    private fun difficulty(id: String, difficulty: Difficulty, stars: Double?, attempts: Int, mode: String) =
        BeatMapDifficulty(id, MapDifficulty(difficulty, mode, stars, ranked = stars != null), attempts)

    private val map = SampleData.beatMaps.first().copy(
        difficulties = listOf(
            difficulty("normal", Difficulty.Normal, 4.61, attempts = 1, mode = "Standard"),
            difficulty("plus", Difficulty.ExpertPlus, 10.86, attempts = 12_345, mode = "Standard"),
            difficulty("one", Difficulty.Expert, null, attempts = 56, mode = "OneSaber"),
        ),
    )

    private fun show(content: MapContent, fontScale: Float = 1f) {
        val info = map.info
        val state = MapUiState(MapHeader(info.name, info.author, info.mapper, info.coverUrl), content)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) { MapScreen(state = state, onEvent = { events += it }) }
            }
        }
    }

    private val longDate = Instant.parse("2025-11-28T12:00:00Z")

    private fun text(text: String) = composeRule.onNodeWithText(text, useUnmergedTree = true)

    @Test
    fun `page shows the map and its leaderboards from the hardest`() {
        show(MapContent.Loaded(map))

        listOf(map.info.name, map.info.author, "Mapped by ${map.info.mapper}", "Length", "BPM", "Uploaded").forEach {
            text(it).assertIsDisplayed()
        }
        text("12,345 attempts").assertIsDisplayed()
        text("1 attempt").assertIsDisplayed()
        text("10.86★").assertIsDisplayed()
        val tops = listOf("Leaderboards", "Expert+", "Normal", "Other modes", "One Saber · Expert")
            .map { text(it).getBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `difficulty opens its leaderboard`() {
        show(MapContent.Loaded(map))

        composeRule.onNodeWithText("Expert+").performClick()
        composeRule.onNodeWithText("One Saber · Expert").performScrollTo().performClick()

        assertEquals(listOf<MapEvent>(MapEvent.OpenLeaderboard("plus"), MapEvent.OpenLeaderboard("one")), events)
    }

    @Test
    fun `map without other modes has no such section`() {
        show(MapContent.Loaded(map.copy(difficulties = map.difficulties.take(2))))

        composeRule.onAllNodesWithText("Other modes").assertCountEquals(0)
    }

    @Test
    fun `map without difficulties says so`() {
        show(MapContent.Loaded(map.copy(difficulties = emptyList())))

        text("No leaderboards").assertIsDisplayed()
    }

    @Test
    fun `error keeps the header and offers a retry`() {
        show(MapContent.Failed(DataError.Network))

        text(map.info.name).assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<MapEvent>(MapEvent.Retry), events)
    }

    @Test
    @Config(qualifiers = "w320dp-h851dp")
    fun `leaderboards keep their place when the map is loaded`() {
        var content by mutableStateOf<MapContent>(MapContent.Loading)
        var fontScale by mutableFloatStateOf(1f)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    MapScreen(MapUiState(MapHeader("Name", "Author", "Mapper", null), content), {})
                }
            }
        }
        AllShapes.forEach { next ->
            listOf(1f, 1.3f, 2f).forEach { scale ->
                composeRule.runOnIdle {
                    shapes = next
                    fontScale = scale
                    content = MapContent.Loading
                }
                val before = text("Leaderboards").getBoundsInRoot().top

                composeRule.runOnIdle { content = MapContent.Loaded(map.copy(uploadedAt = longDate)) }
                val after = text("Leaderboards").getBoundsInRoot().top

                assertEquals("font $scale", before.value, after.value, 1f)
            }
        }
    }

    @Test
    fun `length, bpm and date stand in one line each`() = assertFactsInOneLine()

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun `length, bpm and date stand in one line each on a smaller phone`() = assertFactsInOneLine()

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `length, bpm and date stand in one line each on a narrow phone`() = assertFactsInOneLine()

    private fun assertFactsInOneLine() {
        var loaded by mutableStateOf(map)
        composeRule.setContent {
            BlStatsTheme(shapes = shapes) {
                MapScreen(MapUiState(MapHeader("Name", "Author", "Mapper", null), MapContent.Loaded(loaded)), {})
            }
        }
        val dates = mapOf(
            "2025-09-28" to "Sep 28, 2025",
            "2025-11-10" to "Nov 10, 2025",
            "2025-08-28" to "Aug 28, 2025",
            "2025-05-28" to "May 28, 2025",
        )
        AllShapes.forEach { next ->
            dates.forEach { (day, shown) ->
                composeRule.runOnIdle {
                    shapes = next
                    loaded = map.copy(uploadedAt = Instant.parse("${day}T12:00:00Z"))
                }
                listOf("Length", "BPM", "Uploaded", shown).forEach {
                    assertEquals(it, 1, composeRule.assertNotCut(it).lineCount)
                }
            }
        }
    }

    @Test
    fun `difficulty is read once with its stars`() {
        show(MapContent.Loaded(map))

        val config = composeRule.onNodeWithText("Expert+").fetchSemanticsNode().config

        assertEquals(listOf("10.86 stars"), config[SemanticsProperties.ContentDescription])
        assertEquals(1, config[SemanticsProperties.Text].count { it.text == "Expert+" })
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with a large font`() {
        show(MapContent.Loaded(map), fontScale = 2f)

        AllShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            listOf(
                map.info.name,
                "Uploaded",
                "Expert+",
                "10.86★",
                "12,345 attempts",
                "One Saber · Expert",
                "56 attempts",
            ).forEach { composeRule.assertNotCut(it) }
        }
    }
}
