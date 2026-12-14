package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.CapturedMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ClanScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val loaded = ClanUiState(tag = "UKR", header = ClanHeader.Loaded(SampleClans.ukrDetails))

    private fun show(
        state: ClanUiState = loaded,
        fontScale: Float = 1f,
        onEvent: (ClanEvent) -> Unit = {},
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme {
                    val membersItems = if (state.tab == ClanTab.Members) {
                        flowOf(PagingData.from(SampleClans.members)).collectAsLazyPagingItems()
                    } else {
                        null
                    }
                    val mapsItems = if (state.tab == ClanTab.Maps) {
                        flowOf(PagingData.from<CapturedMap>(SampleClans.capturedMaps)).collectAsLazyPagingItems()
                    } else {
                        null
                    }
                    ClanScreen(state = state, members = membersItems, maps = mapsItems, onEvent = onEvent)
                }
            }
        }
    }

    private fun inHeader(text: String) =
        composeRule.onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag(ClanHeaderTag)), useUnmergedTree = true)

    @Test
    fun `loading header announces one description`() {
        // Шиммер крутится бесконечно: без остановки часов тест не дождался бы покоя.
        composeRule.mainClock.autoAdvance = false
        show(state = ClanUiState(tag = "UKR", header = ClanHeader.Loading))
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onAllNodes(hasContentDescription("Loading clan")).assertCountEquals(1)
    }

    @Test
    fun `loaded header has no loading description`() {
        show()

        composeRule.onAllNodes(hasContentDescription("Loading clan")).assertCountEquals(0)
    }

    @Test
    fun `header shows the clan numbers`() {
        show()

        listOf(
            "UKR",
            "Ukrainian Saber Community",
            "#3",
            "123,456.78pp",
            "142",
            "95.12%",
            "12.34%",
            "321 maps",
        ).forEach { text -> inHeader(text).assertCountEquals(1) }
    }

    @Test
    fun `description is shown as plain text`() {
        show()

        composeRule.onNodeWithText("We play fast maps & have fun").assertIsDisplayed()
    }

    @Test
    fun `no description row for an empty description`() {
        val bare = SampleClans.ukrDetails.copy(description = "")
        show(state = loaded.copy(header = ClanHeader.Loaded(bare)))

        composeRule.onAllNodes(hasText("We play", substring = true)).assertCountEquals(0)
    }

    @Test
    fun `members tab lists members and a tap opens the profile`() {
        val events = mutableListOf<ClanEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithText("Members").assertIsSelected()
        composeRule.onNodeWithText(SampleData.alice.name, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(SampleData.bob.name, substring = true).performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.OpenPlayer(SampleData.bob.id)), events)
    }

    @Test
    fun `captured maps tab lists maps and a tap opens the map leaderboard`() {
        val events = mutableListOf<ClanEvent>()
        show(state = loaded.copy(tab = ClanTab.Maps), onEvent = events::add)

        composeRule.onNodeWithText("Captured maps").assertIsSelected()
        composeRule.onNodeWithText("Falling Stars").assertIsDisplayed()
        composeRule.onNodeWithText("Expert+ · 10.20★").assertIsDisplayed()
        composeRule.onNodeWithText("93.21%").assertIsDisplayed()
        composeRule.onNodeWithText("Moonlight Run").performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.OpenMap("c11111")), events)
    }

    @Test
    fun `switch reports the chosen tab`() {
        val events = mutableListOf<ClanEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithText("Captured maps").performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.TabSelected(ClanTab.Maps)), events)
    }

    @Test
    fun `failed header shows the error and retry replaces the screen`() {
        val events = mutableListOf<ClanEvent>()
        show(state = loaded.copy(header = ClanHeader.Failed(DataError.Network)), onEvent = events::add)

        composeRule.onNodeWithText("Members").assertDoesNotExist()
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.Retry), events)
    }

    private fun assertWholeOnOneLine(text: String) {
        val node = inHeader(text).fetchSemanticsNodes().single()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        assertEquals("'$text' must take one line", 1, layout.lineCount)
        assertFalse("'$text' must not be ellipsized", layout.isLineEllipsized(0))
        // Узел зажат ограничениями родителя, поэтому по границам узла выход за край не виден: проверяем строку.
        assertTrue("'$text' must fit its node", layout.getLineRight(0) <= node.size.width)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `header keeps numbers whole at 360dp and font scale 1_3`() {
        show(fontScale = 1.3f)

        listOf("UKR", "123,456.78pp", "95.12%", "12.34%", "321 maps").forEach(::assertWholeOnOneLine)
        val header = composeRule.onNodeWithTag(ClanHeaderTag).fetchSemanticsNode().boundsInRoot
        inHeader("123,456.78pp").fetchSemanticsNodes().single().boundsInRoot.let {
            assertTrue("pp sticks out of the header: $it vs $header", it.right <= header.right)
        }
    }

    private val manyMembers = (1..60).map { SampleData.alice.copy(id = "p$it", name = "Player $it") }
    private val manyMaps = (1..60).map {
        SampleClans.capturedMaps[0].copy(leaderboardId = "m$it", map = SampleData.maps[0].copy(name = "Map $it"))
    }

    @Test
    fun `switching tabs deep in the list keeps the switch visible`() {
        var state by mutableStateOf(loaded)
        composeRule.setContent {
            BlStatsTheme {
                val members = remember { flowOf(PagingData.from(manyMembers)) }.collectAsLazyPagingItems()
                val maps = remember { flowOf(PagingData.from(manyMaps)) }.collectAsLazyPagingItems()
                ClanScreen(
                    state = state,
                    members = if (state.tab == ClanTab.Members) members else null,
                    maps = if (state.tab == ClanTab.Maps) maps else null,
                    onEvent = {},
                )
            }
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Player 50", substring = true))
        composeRule.onNodeWithText("Captured maps").assertDoesNotExist()

        composeRule.runOnIdle { state = state.copy(tab = ClanTab.Maps) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Captured maps").assertIsDisplayed()
        composeRule.onNodeWithText("Map 1", substring = true).assertExists()
    }

    private val longDescription = (1..12).joinToString("<br>") { "Line $it" }

    private fun descriptionLines(): Int {
        val node = composeRule.onNodeWithText("Line 1", substring = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first().lineCount
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `long description is collapsed and expands with show more`() {
        val long = SampleClans.ukrDetails.copy(description = longDescription)
        show(state = loaded.copy(header = ClanHeader.Loaded(long)))

        assertEquals(6, descriptionLines())
        composeRule.onNodeWithText("Show more").performClick()
        assertEquals(12, descriptionLines())
        composeRule.onNodeWithText("Show less").performClick()
        assertEquals(6, descriptionLines())
        composeRule.onNodeWithText("Show more").assertExists()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `short description has no toggle`() {
        show()

        composeRule.onNodeWithText("Show more").assertDoesNotExist()
        composeRule.onNodeWithText("Show less").assertDoesNotExist()
    }
}
