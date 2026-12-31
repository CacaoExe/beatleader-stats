package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.data.repository.EventRepository
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeEventRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.feature.maps.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Страница события на настоящей ViewModel; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class EventScreenTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val sample = SampleData.events.first().copy(endsAt = Instant.parse("2026-11-07T12:00:00Z"))
    private val longText = (1..40).joinToString("\n") { "Line $it" }
    private val events = FakeEventRepository()
    private val catalog = FakeMapCatalogRepository(playlistMaps = mapOf(101 to SampleData.beatMaps))
    private val openedMaps = mutableListOf<BeatMap>()
    private val openedPlayers = mutableListOf<String>()

    private fun start(
        event: BeatLeaderEvent = sample,
        fontScale: Float = 1f,
        events: EventRepository = this.events,
    ) {
        val viewModel = EventViewModel(eventArguments(event), events, catalog, Clock.fixed(now, ZoneOffset.UTC))
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme {
                    EventRoute(
                        onOpenMap = { openedMaps += it },
                        onOpenPlayer = { openedPlayers += it },
                        viewModel = viewModel,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun texts(text: String) = composeRule.onAllNodesWithText(text, substring = true, useUnmergedTree = true)

    private fun scrollTo(text: String) =
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))

    private fun openMaps() {
        scrollTo("Maps")
        composeRule.onNodeWithText("Maps").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `players show their place and pp in the event and open the profile`() {
        start()

        composeRule.onNodeWithText(sample.name).assertIsDisplayed()
        composeRule.onNodeWithText("Ended Nov 7").assertIsDisplayed()
        composeRule.onNodeWithText(sample.description).assertIsDisplayed()
        val first = SampleData.eventParticipants.first()
        composeRule.onNode(hasText("#1") and hasText("900.00pp") and hasText(first.name, substring = true))
            .assertIsDisplayed()
            .performClick()

        assertEquals(listOf(first.id), openedPlayers)
        assertEquals(emptyList<Int>(), catalog.playlistRequests)
    }

    @Test
    fun `results are shown in the unit of the event`() {
        var state by mutableStateOf(EventUiState(name = "Demo", now = now, scoreUnit = EventScoreUnit.Points))
        val scores = listOf(1240.0, 38.5, 1.0)
        val players = scores.mapIndexed { index, score ->
            SampleData.eventParticipants.first().copy(id = "$index", score = score)
        }
        val paged = MutableStateFlow(PagingData.from(players))
        composeRule.setContent {
            BlStatsTheme { EventScreen(state, paged.collectAsLazyPagingItems(), maps = null, onEvent = {}) }
        }

        fun assertShown(vararg expected: String) =
            expected.forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        assertShown("1,240 points", "38.5 points", "1 point")
        composeRule.runOnIdle { state = state.copy(scoreUnit = EventScoreUnit.Scores) }
        assertShown("1,240 scores", "1 score")
        composeRule.runOnIdle { state = state.copy(scoreUnit = EventScoreUnit.Pp) }
        assertShown("1,240.00pp", "38.50pp", "1.00pp")
    }

    @Test
    fun `unknown place is a dash`() {
        val state = EventUiState(name = "Demo", now = now)
        val players = MutableStateFlow(PagingData.from(listOf(SampleData.eventParticipants.first().copy(rank = 0))))
        composeRule.setContent {
            BlStatsTheme { EventScreen(state, players.collectAsLazyPagingItems(), maps = null, onEvent = {}) }
        }

        composeRule.onNodeWithText("#—").assertIsDisplayed()
    }

    @Test
    fun `maps of the event open their page`() {
        start()
        openMaps()

        composeRule.onNodeWithText(SampleData.beatMaps.first().info.name).performClick()

        assertEquals(listOf(SampleData.beatMaps.first()), openedMaps)
    }

    @Test
    fun `event without a playlist explains it and asks nothing`() {
        start(sample.copy(playlistId = null))
        openMaps()

        composeRule.onNodeWithText("Maps not available").assertIsDisplayed()
        texts("Retry").assertCountEquals(0)
        assertEquals(emptyList<Int>(), catalog.playlistRequests)
    }

    @Test
    fun `a playlist the server lost is explained without a retry`() {
        start(sample.copy(playlistId = 32))
        openMaps()

        composeRule.onNodeWithText("Maps not available").assertIsDisplayed()
        texts("Retry").assertCountEquals(0)
        assertEquals(listOf(32), catalog.playlistRequests)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `network error keeps a reachable retry on a narrow screen with a large font`() {
        catalog.error = DataError.Network
        start(sample.copy(description = longText), fontScale = 2f)
        openMaps()

        scrollTo("Retry")

        composeRule.onNodeWithText("Retry").assertIsDisplayed()
        texts("Maps not available").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp")
    fun `network error keeps a reachable retry in landscape`() {
        events.error = DataError.Network
        start(sample.copy(description = longText))

        scrollTo("Retry")

        composeRule.onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with a large font`() {
        start(fontScale = 2f)

        listOf(sample.name, "Ended Nov 7", "#1", "900.00pp").forEach { composeRule.assertNotCut(it) }
    }

    @Test
    fun `long description opens in full and stays open`() {
        val restoration = StateRestorationTester(composeRule)
        val state = EventUiState(name = "Demo", now = now, description = longText)
        restoration.setContent {
            BlStatsTheme { EventScreen(state, participants = null, maps = null, onEvent = {}) }
        }

        composeRule.onNodeWithText("Show more").performClick()
        scrollTo("Show less")
        composeRule.onNodeWithText("Show less").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()

        scrollTo("Show less")
        composeRule.onNodeWithText("Show less").assertIsDisplayed()
    }

    @Test
    fun `short description has no button`() {
        start()

        texts("Show more").assertCountEquals(0)
    }

    private fun showDescription(text: String): List<EventEvent> {
        val sent = mutableListOf<EventEvent>()
        composeRule.setContent {
            BlStatsTheme {
                EventScreen(
                    state = EventUiState(name = "Demo", now = now, description = text),
                    participants = null,
                    maps = null,
                    onEvent = { sent += it },
                )
            }
        }
        return sent
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun waitForText(text: String) =
        composeRule.waitUntil(timeoutMillis = 10_000) { texts(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `retry loads the players after an error`() {
        val failing = FailingOnce(SampleData.eventParticipants)
        val repository = object : EventRepository by events {
            override fun observeParticipants(eventId: Int) = Pager(PagingConfig(pageSize = 30)) { failing }.flow
        }
        start(events = repository)
        val name = SampleData.eventParticipants.first().name
        waitForText("Retry")
        texts(name).assertCountEquals(0)

        composeRule.onNodeWithText("Retry").performClick()

        waitForText(name)
        texts("Retry").assertCountEquals(0)
    }

    @Test
    fun `collapsed text does not end with empty lines`() {
        val text = "One\nTwo\nThree\nFour\n\n\nFive\nSix\nSeven"
        showDescription(text)

        val layout = layoutOf(text)

        assertEquals(4, layout.lineCount)
        assertTrue("no ellipsis after the last text", layout.isLineEllipsized(3))
        composeRule.onNodeWithText("Show more").performClick()
        assertEquals(9, layoutOf(text).lineCount)
    }

    @Test
    fun `a link below the collapsed part works only when the text is open`() {
        val text = "$longText\nhttps://example.com/rules"
        val sent = showDescription(text)
        val links = SemanticsMatcher.keyIsDefined(SemanticsProperties.LinkTestMarker)
        composeRule.onAllNodes(links, useUnmergedTree = true).assertCountEquals(0)

        composeRule.onNodeWithText("Show more").performClick()
        composeRule.onNodeWithText(text).performFirstLinkClick()

        assertEquals(listOf<EventEvent>(EventEvent.OpenLink("https://example.com/rules")), sent)
    }

    @Test
    fun `a link in the description opens its address`() {
        val text = "Rules: https://example.com/rules, not intent://example.com"
        val opened = showDescription(text)

        composeRule.onNodeWithText(text).performFirstLinkClick()

        assertEquals(listOf<EventEvent>(EventEvent.OpenLink("https://example.com/rules")), opened)
    }
}

/** Первая загрузка не удаётся, следующая отдаёт [items] одной страницей. */
private class FailingOnce<T : Any>(private val items: List<T>) : PagingSource<Int, T>() {
    private var failed = false

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        if (failed) return LoadResult.Page(items, prevKey = null, nextKey = null)
        failed = true
        return LoadResult.Error(DataErrorException(DataError.Network))
    }

    override fun getRefreshKey(state: PagingState<Int, T>): Int? = null
}
