package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.unit.Density
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import kotlinx.coroutines.flow.Flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class PlaylistScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val restoration by lazy { StateRestorationTester(composeRule) }
    private val events = mutableListOf<PlaylistEvent>()
    private var shapes by mutableStateOf(AllShapes.first())
    private val maps = SampleData.beatMaps
    private val header = PlaylistHeader(title = "Pack", owner = "Team", description = "Short text", coverUrl = null)
    private val longText = (1..20).joinToString("\n") { "Line $it" }

    private fun show(
        maps: Flow<PagingData<BeatMap>>,
        header: PlaylistHeader = this.header,
        count: PlaylistMapCount = PlaylistMapCount.Loaded(7),
        fontScale: Float = 1f,
    ) {
        restoration.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    PlaylistScreen(
                        state = PlaylistUiState(header, count),
                        maps = maps.collectAsLazyPagingItems(),
                        onEvent = { events += it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun waitForText(text: String) = composeRule.waitUntil(timeoutMillis = 10_000) {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `page shows the playlist and its maps`() {
        show(loaded(maps))

        listOf("Pack", "by Team", "7 maps", "Short text").forEach {
            composeRule.onNodeWithText(it).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Show more").assertDoesNotExist()
        composeRule.onNodeWithText(maps.first().info.name).performClick()

        assertEquals(listOf<PlaylistEvent>(PlaylistEvent.OpenMap(maps.first())), events)
    }

    @Test
    fun `unknown count is the number of rows once all of them are loaded`() {
        show(loaded(maps), count = PlaylistMapCount.Unknown)

        composeRule.onNodeWithText("${maps.size} maps").assertIsDisplayed()
    }

    @Test
    fun `unknown count is not shown while there are more maps`() {
        show(loaded(maps, endReached = false), count = PlaylistMapCount.Unknown)

        composeRule.onNodeWithText("maps", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(maps.first().info.name).assertIsDisplayed()
    }

    @Test
    fun `playlist that is not found says so without a retry`() {
        show(failed(DataError.NotFound), count = PlaylistMapCount.Unknown)

        composeRule.onNodeWithText("Pack").assertIsDisplayed()
        composeRule.onNodeWithText("Playlist not found").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun `retry after a network error loads the maps and asks for the count`() {
        show(failedOnce(DataError.Network, maps), count = PlaylistMapCount.Unknown)
        waitForText("Retry")

        composeRule.onNodeWithText("Retry").performClick()

        waitForText(maps.first().info.name)
        assertEquals(listOf<PlaylistEvent>(PlaylistEvent.Retry), events)
    }

    @Test
    fun `playlist without known maps says so`() {
        show(loaded(emptyList()), count = PlaylistMapCount.Loaded(0))

        composeRule.onNodeWithText("No maps yet").assertIsDisplayed()
    }

    @Test
    fun `long description collapses and expands`() {
        show(loaded(maps), header.copy(description = longText))

        composeRule.onNodeWithText("Show more").performClick()
        composeRule.onNodeWithText("Show less").performScrollTo().performClick()

        composeRule.onNodeWithText("Show more").assertExists()
    }

    @Test
    @Config(qualifiers = "w393dp-h400dp")
    fun `expanded description stays expanded after scrolling away and after a restore`() {
        val many = List(30) { maps.first().copy(id = "map$it") }
        show(loaded(many), header.copy(description = longText))
        composeRule.onNodeWithText("Show more").performScrollTo().performClick()

        composeRule.onNode(hasScrollAction()).performScrollToIndex(25)
        composeRule.onNodeWithText(longText).assertDoesNotExist()
        composeRule.onNode(hasScrollAction()).performScrollToIndex(0)
        composeRule.onNodeWithText("Show less").assertExists()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToIndex(0)
        composeRule.onNodeWithText("Show less").assertExists()
    }

    @Test
    fun `link in the description reports its address`() {
        show(loaded(maps), header.copy(description = "More info on https://exsii.totalbs.dev/"))

        composeRule.onNodeWithText("More info", substring = true).performFirstLinkClick()

        assertEquals(listOf<PlaylistEvent>(PlaylistEvent.OpenLink("https://exsii.totalbs.dev/")), events)
    }

    private fun linksOf(textStart: String): List<String> {
        val text = composeRule.onNodeWithText(textStart, substring = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        return text.getLinkAnnotations(0, text.length).map { (it.item as LinkAnnotation.Clickable).tag }
    }

    @Test
    fun `a link cut by the collapsed description opens only after show more`() {
        val visible = "https://x.y/a"
        // Шестая строка кончается посреди этого адреса.
        val cut = "https://discord.gg.join-our-pack-and-play-with-us.every-day.example.evil.com/abc"
        show(loaded(maps), header.copy(description = "Line 1 $visible\nLine 2\nLine 3\nLine 4\nLine 5\n$cut\nLine 7"))

        assertEquals(listOf(visible), linksOf("Line 1"))
        composeRule.onNodeWithText("Show more").performClick()
        assertEquals(listOf(visible, cut), linksOf("Line 1"))
        composeRule.onNodeWithText("Show less").performClick()
        assertEquals(listOf(visible), linksOf("Line 1"))
    }

    @Test
    fun `links below the collapsed description are clickable only after show more`() {
        val urls = (1..12).map { "https://x.y/$it" }
        val lines = urls.mapIndexed { index, url -> "Line ${index + 1} $url" }.joinToString("\n")
        show(loaded(maps), header.copy(description = lines))

        val collapsed = linksOf("Line 1")
        assertEquals(urls.take(5), collapsed.take(5))
        // Шестую закрывает многоточие или нет — зависит от ширины; ниже неё ссылок быть не должно.
        assertTrue(collapsed.toString(), collapsed.size <= 6)
        composeRule.onNodeWithText("Show more").performClick()
        assertEquals(urls, linksOf("Line 1"))
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with a large font`() {
        val morse = "-. --- -... --- -.. -.-- .----. ... .-.. .. ... - . -. .. -. --. -.-.--"
        show(loaded(maps), header.copy(title = morse), fontScale = 2f)

        AllShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            listOf(morse, "by Team", "7 maps", "Short text").forEach { composeRule.assertNotCut(it) }
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `retry is reachable on a narrow screen with a large font`() = retryIsReachable()

    @Test
    @Config(qualifiers = "w851dp-h393dp")
    fun `retry is reachable in landscape with a large font`() = retryIsReachable()

    private fun retryIsReachable() {
        show(
            failed(DataError.Network),
            header.copy(description = longText),
            count = PlaylistMapCount.Unknown,
            fontScale = 2f,
        )

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Retry"))
        composeRule.onNodeWithText("Retry").performScrollTo().assertIsDisplayed()
    }
}
