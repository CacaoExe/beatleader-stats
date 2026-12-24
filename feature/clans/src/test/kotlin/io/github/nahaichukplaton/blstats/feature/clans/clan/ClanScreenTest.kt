package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapPp
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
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

private const val FRAMES = 5

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ClanScreenTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    // История пустая: пока она `null`, заглушка мерцает бесконечно, а график проверяет ClanHistoryCardTest.
    private val loaded = ClanUiState(
        tag = "UKR",
        header = ClanHeader.Loaded(SampleClans.ukrDetails),
        history = emptyList(),
    )
    private val mapsTab = loaded.copy(tab = ClanTab.Maps)

    /**
     * Загруженный список. Состояния загрузки заданы явно: без них пустой список считался бы ещё не загруженным.
     * `StateFlow`, а не `flowOf`: Paging берёт из него строки уже на первом кадре, без заглушек.
     */
    private fun <T : Any> loadedPage(items: List<T>): Flow<PagingData<T>> {
        val idle = LoadState.NotLoading(endOfPaginationReached = true)
        return MutableStateFlow(PagingData.from(items, sourceLoadStates = LoadStates(idle, idle, idle)))
    }

    private fun show(
        state: ClanUiState = loaded,
        fontScale: Float = 1f,
        maps: List<ClanMap> = SampleClans.maps,
        onEvent: (ClanEvent) -> Unit = {},
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme {
                    val membersItems = if (state.tab == ClanTab.Members) {
                        remember { loadedPage(SampleClans.members) }.collectAsLazyPagingItems()
                    } else {
                        null
                    }
                    val mapsItems = if (state.tab == ClanTab.Maps) {
                        remember { loadedPage(maps) }.collectAsLazyPagingItems()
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
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w780dp-h225dp")
    fun `retry of a failed clan is reachable in landscape at font scale 2`() {
        val events = mutableListOf<ClanEvent>()
        show(state = loaded.copy(header = ClanHeader.Failed(DataError.Network)), fontScale = 2f, onEvent = events::add)

        composeRule.onNodeWithText("Retry").performScrollTo()
        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        assertTrue("Retry ends at ${retry.bottom}", retry.bottom <= 225.dp)
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.Retry), events)
    }

    @Test
    fun `a failed clan keeps its error at the top in portrait`() {
        show(state = loaded.copy(header = ClanHeader.Failed(DataError.Network)))

        assertTrue(composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot().bottom < 400.dp)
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
    fun `maps tab lists maps and a tap opens the map leaderboard`() {
        val events = mutableListOf<ClanEvent>()
        show(state = mapsTab, onEvent = events::add)

        composeRule.onNodeWithText("Maps").assertIsSelected()
        composeRule.onNodeWithText("Falling Stars").assertIsDisplayed()
        composeRule.onNodeWithText("Expert+ · 10.20★").assertIsDisplayed()
        composeRule.onNodeWithText("93.21%").assertIsDisplayed()
        composeRule.onNodeWithText("Moonlight Run").performClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.OpenMap("c11111")), events)
    }

    private fun mapRow(name: String) = composeRule.onNode(hasText(name) and hasClickAction())

    @Test
    fun `only a captured map has the captured mark`() {
        show(state = mapsTab)

        mapRow("Falling Stars").assert(hasText("Captured")).assert(hasText("4,321.50pp"))
        mapRow("Falling Stars").assert(!hasText("Clan rank", substring = true))
        mapRow("Moonlight Run").assert(!hasText("Captured")).assert(hasText("Clan rank #2"))
    }

    @Test
    fun `lead and deficit are shown instead of pp`() {
        show(
            state = mapsTab.copy(mapSort = ClanMapSort.EasiestToLose),
            maps = listOf(
                SampleClans.maps[0].copy(pp = ClanMapPp.Lead(1.6)),
                SampleClans.maps[1].copy(pp = ClanMapPp.Deficit(0.4)),
            ),
        )

        mapRow("Falling Stars").assert(hasText("+1.60pp")).assert(hasText("ahead"))
        mapRow("Moonlight Run").assert(hasText("-0.40pp")).assert(hasText("behind"))
        // TalkBack читает фразу целиком, а не число и слово по отдельности.
        mapRow("Falling Stars").assert(hasContentDescription("1.60pp ahead"))
        mapRow("Moonlight Run").assert(hasContentDescription("0.40pp behind"))
    }

    @Test
    fun `a difference that rounds to zero is a tie`() {
        show(
            state = mapsTab.copy(mapSort = ClanMapSort.EasiestToLose),
            maps = listOf(
                SampleClans.maps[0].copy(pp = ClanMapPp.Lead(0.0)),
                SampleClans.maps[1].copy(pp = ClanMapPp.Deficit(0.004)),
            ),
        )

        listOf("Falling Stars", "Moonlight Run").forEach { name ->
            mapRow(name).assert(hasText("Tied")).assert(!hasText("0.00pp", substring = true))
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `lead and deficit stay whole on a narrow screen at font scale 2`() {
        show(
            state = mapsTab.copy(mapSort = ClanMapSort.EasiestToCapture, header = headerWith(description = "")),
            fontScale = 2f,
            maps = listOf(SampleClans.maps[1].copy(pp = ClanMapPp.Deficit(123.45))),
        )
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(1)

        val row = hasAnyAncestor(hasClickAction())
        listOf("-123.45pp", "behind").forEach { text ->
            assertWholeOnOneLine(text, composeRule.onNode(hasText(text) and row, useUnmergedTree = true))
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `map values stay whole at font scale 2`() {
        show(
            state = mapsTab.copy(mapSort = ClanMapSort.EasiestToLose, header = headerWith(description = "")),
            fontScale = 2f,
            maps = listOf(SampleClans.maps[0].copy(pp = ClanMapPp.Lead(1234.56))),
        )
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(1)

        val row = hasAnyAncestor(hasClickAction())
        listOf("Captured", "+1,234.56pp", "ahead", "93.21%").forEach { text ->
            assertWholeOnOneLine(text, composeRule.onNode(hasText(text) and row, useUnmergedTree = true))
        }
    }

    @Test
    fun `every map sort has its own empty state`() {
        var sort by mutableStateOf(ClanMapSort.CapturedFirst)
        composeRule.setContent {
            BlStatsTheme {
                ClanScreen(
                    state = mapsTab.copy(mapSort = sort),
                    members = null,
                    maps = remember { loadedPage(emptyList<ClanMap>()) }.collectAsLazyPagingItems(),
                    onEvent = {},
                )
            }
        }

        composeRule.onNodeWithText("No maps yet").assertExists()
        composeRule.runOnIdle { sort = ClanMapSort.EasiestToLose }
        composeRule.onNodeWithText("No captured maps").assertExists()
        composeRule.runOnIdle { sort = ClanMapSort.EasiestToCapture }
        composeRule.onNodeWithText("Nothing left to capture").assertExists()
    }

    @Test
    fun `sort menus report the chosen order`() {
        val events = mutableListOf<ClanEvent>()
        var state by mutableStateOf(loaded)
        composeRule.setContent {
            BlStatsTheme { ClanScreen(state = state, members = null, maps = null, onEvent = events::add) }
        }

        composeRule.onNodeWithText("Sort by: PP").performClick()
        composeRule.onNodeWithText("Accuracy").performClick()
        composeRule.runOnIdle { state = mapsTab }
        composeRule.onNodeWithText("Sort by: Captured first").performClick()
        composeRule.onNodeWithText("Easiest to lose").performClick()
        composeRule.onNodeWithText("Sort by: Captured first").performClick()
        composeRule.onNodeWithText("Easiest to capture").performClick()

        assertEquals(
            listOf(
                ClanEvent.MemberSortSelected(ClanMemberSort.Accuracy),
                ClanEvent.MapSortSelected(ClanMapSort.EasiestToLose),
                ClanEvent.MapSortSelected(ClanMapSort.EasiestToCapture),
            ),
            events,
        )
    }

    @Test
    fun `changing the sort keeps the scroll position while the new list loads`() {
        var isLoading by mutableStateOf(true)
        var state by mutableStateOf(mapsTab)
        composeRule.setContent {
            BlStatsTheme {
                val first = remember { loadedPage(manyMaps) }.collectAsLazyPagingItems()
                val loading = remember { emptyFlow<PagingData<ClanMap>>() }.collectAsLazyPagingItems()
                val second = remember { loadedPage(manyMaps.takeLast(30)) }.collectAsLazyPagingItems()
                val maps = when {
                    state.mapSort == ClanMapSort.CapturedFirst -> first
                    isLoading -> loading
                    else -> second
                }
                ClanScreen(state = state, members = null, maps = maps, onEvent = {})
            }
        }
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(1)
        fun tabsTop() = composeRule.onNodeWithText("Maps").fetchSemanticsNode().boundsInRoot.top
        val before = tabsTop()

        // Заглушки мерцают бесконечно: дальше кадры идут вручную.
        composeRule.mainClock.autoAdvance = false
        fun change(action: () -> Unit) {
            composeRule.runOnUiThread {
                action()
                Snapshot.sendApplyNotifications()
            }
            repeat(FRAMES) { composeRule.mainClock.advanceTimeByFrame() }
        }
        change { state = state.copy(mapSort = ClanMapSort.EasiestToLose) }
        composeRule.onNode(hasContentDescription("Loading")).assertExists()
        assertEquals(before, tabsTop(), 0.5f)

        change { isLoading = false }
        composeRule.onNodeWithText("Map 31").assertExists()
        assertEquals(before, tabsTop(), 0.5f)
    }

    @Test
    fun `history card needs at least two points`() {
        show(state = loaded.copy(history = SampleClans.history.take(1)))

        composeRule.onNodeWithText("History").assertDoesNotExist()
        composeRule.onNodeWithText("Members").assertIsDisplayed()
    }

    @Test
    fun `switch reports the chosen tab`() {
        val events = mutableListOf<ClanEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithText("Maps").performClick()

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

    private fun assertWholeOnOneLine(text: String, interaction: SemanticsNodeInteraction = inHeader(text).onFirst()) {
        val node = interaction.fetchSemanticsNode()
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
        SampleClans.maps[0].copy(leaderboardId = "m$it", map = SampleData.maps[0].copy(name = "Map $it"))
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
        composeRule.onNodeWithText("Maps").assertDoesNotExist()

        composeRule.runOnIdle { state = state.copy(tab = ClanTab.Maps) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Maps").assertIsDisplayed()
        composeRule.onNodeWithText("Map 1", substring = true).assertExists()
    }

    @Test
    fun `returning to the page keeps the place in the list`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            BlStatsTheme {
                val members = remember { loadedPage(manyMembers) }.collectAsLazyPagingItems()
                ClanScreen(state = loaded, members = members, maps = null, onEvent = {})
            }
        }
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Player 50", substring = true))

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Player 50", substring = true).assertIsDisplayed()
    }

    private fun headerWith(description: String) =
        ClanHeader.Loaded(SampleClans.ukrDetails.copy(description = description))

    @Test
    fun `a link in the description reports its address`() {
        val events = mutableListOf<ClanEvent>()
        val raw = "Join <a href=\"https://discord.gg/abc\">our site https://good.com</a>, ok"
        show(state = loaded.copy(header = headerWith(raw)), onEvent = events::add)

        val description = composeRule.onNodeWithText("Join https://discord.gg/abc, ok")
        description.assertIsDisplayed()
        description.performFirstLinkClick()

        assertEquals(listOf<ClanEvent>(ClanEvent.OpenLink("https://discord.gg/abc")), events)
    }

    @Test
    fun `a script address is not a link`() {
        show(state = loaded.copy(header = headerWith("<a href=\"javascript:alert(1)\">Join</a>")))

        val text = composeRule.onNodeWithText("Join").fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertTrue(text.getLinkAnnotations(0, text.length).isEmpty())
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a description with links still collapses`() {
        val lines = (1..12).joinToString("<br>") { "Line $it https://x.y/$it" }
        show(state = loaded.copy(header = headerWith(lines)))

        assertEquals(6, descriptionLines())
        composeRule.onNodeWithText("Show more").performClick()
        assertEquals(12, descriptionLines())
    }

    private fun linksOf(textStart: String): List<String> {
        val text = composeRule.onNodeWithText(textStart, substring = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text].single()
        return text.getLinkAnnotations(0, text.length).map { (it.item as LinkAnnotation.Clickable).tag }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a link cut by the collapsed description opens only after show more`() {
        val visible = "https://x.y/a"
        val cut = "https://discord.gg.join-our-clan-and-play-with-us.every-day.example.evil.com/abc"
        val raw = "Line 1 $visible<br>Line 2<br>Line 3<br>Line 4<br>Line 5<br>$cut<br>Line 7"
        show(state = loaded.copy(header = headerWith(raw)))

        assertEquals(6, descriptionLines())
        assertEquals(listOf(visible), linksOf("Line 1"))
        composeRule.onNodeWithText("Show more").performClick()
        assertEquals(listOf(visible, cut), linksOf("Line 1"))
        composeRule.onNodeWithText("Show less").performClick()
        assertEquals(listOf(visible), linksOf("Line 1"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `links below the collapsed description are not clickable`() {
        val lines = (1..12).joinToString("<br>") { "Line $it https://x.y/$it" }
        show(state = loaded.copy(header = headerWith(lines)))

        assertEquals((1..5).map { "https://x.y/$it" }, linksOf("Line 1").take(5))
        assertTrue(linksOf("Line 1").toString(), linksOf("Line 1").size <= 6)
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
