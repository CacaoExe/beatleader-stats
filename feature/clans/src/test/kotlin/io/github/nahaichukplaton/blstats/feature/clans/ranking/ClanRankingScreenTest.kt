package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.MutableStateFlow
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

private val Idle = LoadState.NotLoading(endOfPaginationReached = true)

private const val PageSize = 20

/** Сколько заглушек показывает `indexedPagedRows`. */
private const val SkeletonRows = 6

private const val EmptyMineTitle = "No clans to show"
private const val EmptyMineText = "Clans of your pinned profile show up here. If it is already in a clan, check your " +
    "connection and try again."

/** Настоящая постраничная загрузка [clans]; при [failFirst] первая попытка падает. */
private class ClanPages(private val clans: List<ClanSummary>, private var failFirst: Boolean = false) :
    PagingSource<Int, ClanSummary>() {
    override fun getRefreshKey(state: PagingState<Int, ClanSummary>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, ClanSummary> {
        if (failFirst) {
            failFirst = false
            return LoadResult.Error(DataErrorException(DataError.Network))
        }
        val page = params.key ?: 0
        val data = clans.drop(page * PageSize).take(PageSize)
        return LoadResult.Page(data, prevKey = null, nextKey = (page + 1).takeIf { it * PageSize < clans.size })
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClanRankingScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Все значения разные, чтобы одно нельзя было принять за другое. */
    private val cats = SampleClans.catt.copy(
        rank = 7,
        capturedMapsCount = 40,
        averageAccuracy = 0.9312,
        averageRank = 9800.4,
    )
    private val clans = listOf(SampleClans.ukr, cats)
    private val many = (1..40).map { SampleClans.ukr.copy(id = 100 + it, tag = "T$it", name = "Clan $it", rank = it) }

    /** У профиля столько кланов не бывает, но на них видно место прокрутки. PP растёт вместе с номером. */
    private val manyMine = (1..40).map {
        SampleClans.ukr.copy(id = 200 + it, tag = "M$it", name = "Mine $it", rank = it, pp = 100.0 * it)
    }

    private var state by mutableStateOf(ClanRankingUiState())
    private var ranking by mutableStateOf<ClanRanking?>(null)
    private val events = mutableListOf<ClanRankingEvent>()

    private fun rankingOf(
        sort: ClanSort = ClanSort.Captured,
        search: String = "",
        data: PagingData<ClanSummary> = page(clans),
    ) = ClanRanking(ClanRankingQuery(sort, search), flowOf(data))

    private fun page(clans: List<ClanSummary>, refresh: LoadState = Idle) =
        PagingData.from(clans, sourceLoadStates = LoadStates(refresh, Idle, Idle))

    @Suppress("LongParameterList") // Каждый тест задаёт одно-два значения.
    private fun show(
        sort: ClanSort = ClanSort.Captured,
        search: String = "",
        tab: ClanRankingTab = ClanRankingTab.All,
        myClans: List<ClanSummary>? = emptyList(),
        data: PagingData<ClanSummary> = page(clans),
        fontScale: Float = 1f,
        shapes: BlStatsShapes = SkewedShapes,
        restoration: StateRestorationTester? = null,
        onOpenGlobalMap: () -> Unit = {},
    ) {
        state = ClanRankingUiState(sort = sort, query = search, tab = tab, myClans = myClans)
        ranking = rankingOf(sort, search, data)
        val content: @Composable () -> Unit = {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    ClanRankingScreen(
                        state = state,
                        shown = ranking?.query,
                        clans = ranking?.clans?.collectAsLazyPagingItems(),
                        onEvent = { event ->
                            events += event
                            // Поле ввода без нового текста в состоянии откатывает ввод.
                            if (event is ClanRankingEvent.QueryChanged) state = state.copy(query = event.query)
                            if (event is ClanRankingEvent.TabSelected) state = state.copy(tab = event.tab)
                        },
                        onOpenGlobalMap = onOpenGlobalMap,
                    )
                }
            }
        }
        if (restoration != null) restoration.setContent(content) else composeRule.setContent(content)
        composeRule.waitForIdle()
    }

    private fun showPaged(source: ClanPages, sort: ClanSort = ClanSort.Captured) {
        show(sort = sort)
        val config = PagingConfig(pageSize = PageSize, initialLoadSize = PageSize, enablePlaceholders = false)
        ranking = ClanRanking(ClanRankingQuery(sort), Pager(config) { source }.flow)
        composeRule.waitForIdle()
    }

    private fun waitForText(text: String) = composeRule.waitUntil(timeoutMillis = 10_000) {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun list(): SemanticsNodeInteraction = composeRule.onNode(hasScrollToIndexAction())

    private fun assertAbsent(text: String) = composeRule.onAllNodesWithText(text).assertCountEquals(0)

    @Test
    fun `each sort shows its own value next to the players`() {
        val expected = mapOf(
            ClanSort.Captured to "40 maps",
            ClanSort.Pp to "99,000.00pp",
            ClanSort.Accuracy to "93.12%",
            ClanSort.Players to "99,000.00pp",
            ClanSort.AverageRank to "avg #9,800",
        )
        show()
        ClanSort.entries.forEach { sort ->
            state = state.copy(sort = sort)
            ranking = rankingOf(sort)
            composeRule.waitForIdle()

            composeRule.onNodeWithText(expected.getValue(sort)).assertIsDisplayed()
            composeRule.onNodeWithText("12 players").assertIsDisplayed()
            expected.values.distinct().filter { it != expected[sort] }.forEach(::assertAbsent)
        }
    }

    @Test
    fun `numbers are places in the list, not the captured rank`() {
        show(sort = ClanSort.Pp)

        composeRule.onNode(hasText("#1") and hasText("UKR")).assertIsDisplayed()
        composeRule.onNode(hasText("#2") and hasText("CATT")).assertIsDisplayed()
        assertAbsent("#3")
        assertAbsent("#7")
    }

    @Test
    fun `search by captured maps shows the real rank`() {
        show(search = "cat", data = page(listOf(cats)))

        composeRule.onNode(hasText("#7") and hasText("CATT")).assertIsDisplayed()
        assertAbsent("#1")
    }

    @Test
    fun `search in another sort shows no numbers`() {
        show(sort = ClanSort.Pp, search = "cat", data = page(listOf(cats)))

        composeRule.onNodeWithText("CATT").assertIsDisplayed()
        composeRule.onAllNodesWithText("#", substring = true).assertCountEquals(0)
    }

    @Test
    fun `my clans have their own tab with the official places`() {
        show(myClans = listOf(cats, SampleClans.ukr), data = page(many))
        composeRule.onNodeWithText("All clans").assertIsSelected()
        composeRule.onNodeWithText("My clans").assertIsNotSelected()
        assertAbsent("CATT")

        composeRule.onNodeWithText("My clans").performClick()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.TabSelected(ClanRankingTab.Mine)), events)
        composeRule.onNodeWithText("My clans").assertIsSelected()
        composeRule.onNodeWithText("All clans").assertIsNotSelected()
        // У UKR захвачено больше карт, хотя в профиле он второй.
        val first = composeRule.onNode(hasText("#3") and hasText("UKR")).assertIsDisplayed()
        val second = composeRule.onNode(hasContentDescription("Place 7, Cats, CATT, Captured maps: 40, 12 players"))
        assertTrue(first.getUnclippedBoundsInRoot().bottom < second.getUnclippedBoundsInRoot().top)
        assertAbsent("Clan 1")
    }

    @Test
    fun `my clans have no number in another sort`() {
        show(sort = ClanSort.Pp, tab = ClanRankingTab.Mine, myClans = listOf(cats))

        composeRule.onNodeWithText("99,000.00pp").assertIsDisplayed()
        composeRule.onAllNodesWithText("#", substring = true).assertCountEquals(0)
    }

    @Test
    fun `switch and the row under it stand still on both tabs in every state`() {
        show()
        val known = state to ranking
        val expected = topBlocks()
        val failed = page(emptyList(), refresh = LoadState.Error(DataErrorException(DataError.Network)))

        ClanRankingTab.entries.forEach { tab ->
            state = known.first.copy(tab = tab)
            listOf(ranking, rankingOf(data = page(emptyList())), rankingOf(data = failed), null).forEach {
                ranking = it
                composeRule.waitForIdle()
                assertEquals("$tab", expected, topBlocks())
            }
            ranking = known.second
            // Последнее состояние с бесконечным бликом заглушек.
            listOf(listOf(cats), emptyList(), null).forEach {
                state = state.copy(myClans = it)
                composeRule.mainClock.advanceTimeByFrame()
                assertEquals("$tab, my clans $it", expected, topBlocks())
            }
        }
        // Пока сортировка не прочитана, меню ещё нет, но остальное уже на месте.
        state = ClanRankingUiState(myClans = emptyList())
        composeRule.waitForIdle()
        assertEquals(expected, topBlocks())
    }

    private fun topBlocks() = listOf("All clans", "My clans", "Global map").map {
        composeRule.onNodeWithText(it).assertIsDisplayed().getUnclippedBoundsInRoot()
    }

    @Test
    fun `switch fills the row above the buttons`() {
        show()

        val all = composeRule.onNodeWithText("All clans").getUnclippedBoundsInRoot()
        val mine = composeRule.onNodeWithText("My clans").getUnclippedBoundsInRoot()
        val map = composeRule.onNodeWithText("Global map").getUnclippedBoundsInRoot()
        assertEquals(16f, all.left.value, 1f)
        assertEquals(344f, mine.right.value, 1f)
        assertTrue("$all, $map", all.bottom <= map.top)
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `switch labels fit the narrowest screen at the largest font`() = assertSwitchFits(SkewedShapes)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `pill switch labels fit the narrowest screen at the largest font`() = assertSwitchFits(PillShapes)

    private fun assertSwitchFits(shapes: BlStatsShapes) {
        show(fontScale = 2f, shapes = shapes)

        listOf("All clans", "My clans").forEach { label ->
            assertNotCut(label)
            val bounds = composeRule.onNodeWithText(label).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("$bounds", bounds.left >= 15.dp && bounds.right <= 305.dp)
        }
    }

    private fun assertNotCut(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val lines = layout.multiParagraph
        val ellipsized = (0 until lines.lineCount).any(lines::isLineEllipsized)
        assertFalse("'$text' is cut", lines.didExceedMaxLines || ellipsized)
        // Самое длинное слово помещается в строку и не переносится посередине.
        assertTrue("'$text' breaks inside a word", lines.minIntrinsicWidth <= layout.size.width + 1)
    }

    @Test
    fun `each tab keeps its place`() {
        val restoration = StateRestorationTester(composeRule)
        show(myClans = manyMine, data = page(many), restoration = restoration)
        ranking = ClanRanking(ClanRankingQuery(ClanSort.Captured), MutableStateFlow(page(many)))
        composeRule.waitForIdle()
        list().performScrollToIndex(30)

        openTab(ClanRankingTab.Mine)
        composeRule.onNodeWithText("Mine 1").assertIsDisplayed()
        list().performScrollToIndex(20)
        openTab(ClanRankingTab.All)
        composeRule.onNodeWithText("Clan 30").assertIsDisplayed()
        assertAbsent("Clan 1")

        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Clan 30").assertIsDisplayed()
        openTab(ClanRankingTab.Mine)
        composeRule.onNodeWithText("Mine 20").assertIsDisplayed()
        assertAbsent("Mine 1")
    }

    private fun openTab(tab: ClanRankingTab) {
        state = state.copy(tab = tab)
        composeRule.waitForIdle()
    }

    @Test
    fun `new sort orders my clans again from the top`() {
        show(tab = ClanRankingTab.Mine, myClans = manyMine)
        list().performScrollToIndex(20)
        assertAbsent("Mine 1")

        // Список рейтинга ещё прежний: «My clans» его не ждут.
        state = state.copy(sort = ClanSort.Pp)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Mine 40").assertIsDisplayed()
        composeRule.onNodeWithText("4,000.00pp").assertIsDisplayed()
        composeRule.onNodeWithText("My clans").assertIsDisplayed()
    }

    @Test
    fun `failed ranking does not touch my clans`() {
        val failed = LoadState.Error(DataErrorException(DataError.Network))
        show(tab = ClanRankingTab.Mine, myClans = listOf(cats), data = page(emptyList(), refresh = failed))

        composeRule.onNodeWithText("CATT").assertIsDisplayed()
        assertAbsent("Retry")

        ranking = null
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CATT").assertIsDisplayed()
    }

    @Test
    fun `missing my clans do not touch the ranking`() {
        show(myClans = emptyList())

        composeRule.onNodeWithText("UKR").assertIsDisplayed()
        assertAbsent(EmptyMineTitle)
        assertAbsent("Retry")
    }

    @Test
    fun `my clans show placeholders while they load`() {
        show(tab = ClanRankingTab.Mine, myClans = listOf(cats))
        val row = composeRule.onNodeWithText("CATT").getUnclippedBoundsInRoot()

        state = state.copy(myClans = null)
        waitForSkeleton()

        val block = composeRule.onNodeWithContentDescription("Loading").getUnclippedBoundsInRoot()
        assertEquals(row.top, block.top)
        assertAbsent("CATT")
        assertAbsent(EmptyMineTitle)

        state = state.copy(myClans = listOf(cats))
        waitForText("CATT")
        composeRule.onAllNodes(hasContentDescription("Loading")).assertCountEquals(0)
    }

    @Test
    fun `no my clans offers a retry`() {
        show(tab = ClanRankingTab.Mine, myClans = emptyList())

        composeRule.onNodeWithText(EmptyMineTitle).assertIsDisplayed()
        composeRule.onNodeWithText(EmptyMineText).assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.Retry), events)
        assertAbsent("UKR")
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp")
    fun `retry of my clans is reachable on a small screen at the largest font`() {
        show(tab = ClanRankingTab.Mine, myClans = emptyList(), fontScale = 2f)

        list().performScrollToNode(hasText("Retry"))
        assertNotCut(EmptyMineTitle)
        assertNotCut(EmptyMineText)
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.Retry), events)
    }

    @Test
    fun `new sort scrolls the list to the top`() {
        show(data = page(many))
        list().performScrollToIndex(30)
        assertAbsent("Clan 1")

        state = state.copy(sort = ClanSort.Pp)
        ranking = rankingOf(ClanSort.Pp, data = page(many.reversed()))
        composeRule.waitForIdle()

        composeRule.onNode(hasText("#1") and hasText("Clan 40")).assertIsDisplayed()
        composeRule.onNodeWithText("Sort by: PP").assertIsDisplayed()
    }

    @Test
    fun `numbers go on from page to page`() {
        // Место в списке обратно `rank`, чтобы их нельзя было спутать.
        showPaged(ClanPages(many.reversed()), sort = ClanSort.Pp)
        waitForText("Clan 40")
        list().performScrollToIndex(PageSize)
        waitForText("Clan 20")
        list().performScrollToIndex(PageSize + 5)

        composeRule.onNode(hasText("#25") and hasText("Clan 16")).assertIsDisplayed()
    }

    @Test
    fun `retry loads the ranking that failed`() {
        showPaged(ClanPages(clans, failFirst = true))
        waitForText("Retry")

        composeRule.onNodeWithText("Retry").performClick()

        waitForText("UKR")
        assertAbsent("Retry")
    }

    @Test
    fun `open sort menu survives a rotation`() {
        val restoration = StateRestorationTester(composeRule)
        show(sort = ClanSort.Pp, restoration = restoration)
        composeRule.onNodeWithText("Sort by: PP").performClick()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Sort by: PP").assertExists()
        composeRule.onNodeWithText("Average rank").assertIsDisplayed()
    }

    @Test
    fun `scroll position survives a rotation`() {
        val restoration = StateRestorationTester(composeRule)
        show(data = page(many), restoration = restoration)
        // Как и `cachedIn` во ViewModel, поток сразу отдаёт уже загруженные строки.
        ranking = ClanRanking(ClanRankingQuery(ClanSort.Captured), MutableStateFlow(page(many)))
        composeRule.waitForIdle()
        list().performScrollToIndex(30)

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Clan 30").assertIsDisplayed()
        assertAbsent("Clan 1")
    }

    @Test
    fun `failed load after a sort change shows retry instead of the old rows`() {
        show()

        ranking = rankingOf(
            ClanSort.Pp,
            data = page(emptyList(), refresh = LoadState.Error(DataErrorException(DataError.Network))),
        )
        composeRule.waitForIdle()

        assertAbsent("UKR")
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.Retry), events)
    }

    @Test
    fun `nothing is shown below the search until the sort is known`() {
        show()
        state = ClanRankingUiState(myClans = listOf(cats))
        ranking = null
        composeRule.waitForIdle()

        ClanRankingTab.entries.forEach { tab ->
            openTab(tab)
            composeRule.onNodeWithText("Clan tag or name").assertIsDisplayed()
            composeRule.onAllNodesWithText("Sort by", substring = true).assertCountEquals(0)
            assertAbsent("CATT")
            assertAbsent("No clans yet")
            assertAbsent(EmptyMineTitle)
        }
    }

    @Test
    fun `tap on a row opens that clan`() {
        show(myClans = listOf(SampleClans.ukr))

        composeRule.onNodeWithText("Cats").performClick()
        openTab(ClanRankingTab.Mine)
        composeRule.onNodeWithText("UKR").performClick()

        assertEquals(listOf(ClanRankingEvent.OpenClan("CATT"), ClanRankingEvent.OpenClan("UKR")), events)
    }

    @Test
    fun `sort menu offers all sorts and reports the choice`() {
        show()

        composeRule.onNodeWithText("Sort by: Captured maps").performClick()
        listOf("PP", "Accuracy", "Players").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithText("Average rank").performClick()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.SortSelected(ClanSort.AverageRank)), events)
    }

    @Test
    fun `typing and the search key are reported`() {
        show()

        composeRule.onNode(hasSetTextAction()).performTextInput("cat")
        composeRule.onNode(hasSetTextAction()).performImeAction()

        assertEquals(listOf(ClanRankingEvent.QueryChanged("cat"), ClanRankingEvent.SearchSubmitted), events)
    }

    @Test
    fun `search key repeats a failed search`() {
        val failed = LoadState.Error(DataErrorException(DataError.Network))
        show(search = "cat", data = page(emptyList(), refresh = failed))

        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.onNode(hasSetTextAction()).performImeAction()

        assertEquals(listOf(ClanRankingEvent.SearchSubmitted, ClanRankingEvent.Retry), events)
    }

    @Test
    fun `search key does not repeat a failed search for another text`() {
        val failed = LoadState.Error(DataErrorException(DataError.Network))
        show(search = "cat", data = page(emptyList(), refresh = failed))
        // Набрали «dog», а список ещё от «cat»: задержка не прошла.
        state = state.copy(query = "dog")
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.onNode(hasSetTextAction()).performImeAction()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.SearchSubmitted), events)
    }

    @Test
    fun `search key on my clans does not repeat the failed ranking`() {
        val failed = LoadState.Error(DataErrorException(DataError.Network))
        show(tab = ClanRankingTab.Mine, myClans = listOf(cats), data = page(emptyList(), refresh = failed))

        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.onNode(hasSetTextAction()).performImeAction()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.SearchSubmitted), events)
    }

    @Test
    fun `clear button empties the search`() {
        show(search = "cat")

        composeRule.onNodeWithContentDescription("Clear", substring = true).performClick()

        assertEquals(listOf<ClanRankingEvent>(ClanRankingEvent.QueryChanged("")), events)
    }

    @Test
    fun `search without matches has its own empty state`() {
        show(search = "zzz", data = page(emptyList()))

        composeRule.onNodeWithText("No clans found").assertIsDisplayed()
        composeRule.onNodeWithText("Nothing matches “zzz”", substring = true).assertIsDisplayed()
        assertAbsent("No clans yet")
    }

    @Test
    fun `search hints at another sort only where small clans are left out`() {
        show(search = "zzz", data = page(emptyList()))
        ClanSort.entries.forEach { sort ->
            ranking = rankingOf(sort, search = "zzz", data = page(emptyList()))
            composeRule.waitForIdle()

            val partial = sort == ClanSort.Accuracy || sort == ClanSort.AverageRank
            composeRule.onNodeWithText("No clans found").assertIsDisplayed()
            composeRule.onNodeWithText("Nothing matches “zzz”", substring = true).assertIsDisplayed()
            composeRule.onAllNodesWithText("This sort leaves out small clans", substring = true)
                .assertCountEquals(if (partial) 1 else 0)
            composeRule.onAllNodesWithText("Check the spelling", substring = true)
                .assertCountEquals(if (partial) 0 else 1)
        }
    }

    @Test
    fun `global map button is there even when the ranking is empty`() {
        var opened = 0
        show(data = page(emptyList()), onOpenGlobalMap = { opened++ })

        composeRule.onNodeWithText("Global map").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `global map button does not jump when the saved sort is read`() = assertButtonStays(fontScale = 1f)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `global map button fits the narrowest screen at the largest font and stays there`() {
        assertButtonStays(fontScale = 2f)

        val button = composeRule.onNodeWithText("Global map").getUnclippedBoundsInRoot()
        val chip = composeRule.onNodeWithText("Sort by: Captured maps").getUnclippedBoundsInRoot()
        assertTrue("$button", button.left >= 16.dp && button.right <= 304.dp)
        assertTrue("$button and $chip are too close", chip.top >= button.bottom + 8.dp || chip.left >= button.right)
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText("Global map", useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val label = layouts.single()
        val needed = label.multiParagraph.maxIntrinsicWidth
        assertTrue("label is cut: ${label.size}, needs $needed", needed <= label.size.width + 1)
        assertEquals(1, label.lineCount)
    }

    private fun assertButtonStays(fontScale: Float) {
        show(fontScale = fontScale)
        val known = state to ranking
        state = ClanRankingUiState()
        ranking = null
        composeRule.waitForIdle()
        val before = composeRule.onNodeWithText("Global map").assertIsDisplayed().getUnclippedBoundsInRoot()

        state = known.first
        ranking = known.second
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sort by: Captured maps").assertIsDisplayed()
        assertEquals(before, composeRule.onNodeWithText("Global map").getUnclippedBoundsInRoot())
    }

    @Test
    fun `empty ranking shows the empty state`() {
        show(data = page(emptyList()))

        composeRule.onNodeWithText("No clans yet").assertIsDisplayed()
    }

    @Test
    fun `row is read as one phrase`() {
        show(sort = ClanSort.AverageRank)
        composeRule.onNode(
            hasContentDescription("Place 2, Cats, CATT, Average rank: 9,800, 12 players") and hasClickAction(),
        ).assertIsDisplayed()

        ranking = rankingOf(ClanSort.Captured)
        composeRule.waitForIdle()
        composeRule.onNode(hasContentDescription("Place 2, Cats, CATT, Captured maps: 40, 12 players"))
            .assertIsDisplayed()

        ranking = rankingOf(ClanSort.Pp, search = "cat", data = page(listOf(cats)))
        composeRule.waitForIdle()
        composeRule.onNode(hasContentDescription("Cats, CATT, 99,000.00pp, 12 players")).assertIsDisplayed()
    }

    @Test
    fun `icons line up for short and long numbers`() = assertRowsLineUp(fontScale = 1f)

    @Test
    fun `icons line up at a larger font`() = assertRowsLineUp(fontScale = 1.3f)

    /** Значок не виден тестам, но тег стоит от него на постоянном расстоянии. */
    private fun assertRowsLineUp(fontScale: Float) {
        val rows = listOf(cats.copy(id = 9, tag = "FAR", rank = 1235)) + clans
        // Поиск показывает официальные места: короткие и длинные номера стоят рядом.
        show(search = "a", myClans = rows, data = page(rows), fontScale = fontScale)

        ClanRankingTab.entries.forEach { tab ->
            openTab(tab)
            composeRule.onNodeWithText("#1,235").assertIsDisplayed()
            val lefts = listOf("FAR", "UKR", "CATT").map(::tagLeft)
            lefts.forEach { assertEquals("$tab $lefts", lefts.first(), it, 0.1f) }
        }
    }

    private fun tagLeft(tag: String): Float =
        composeRule.onNodeWithText(tag, useUnmergedTree = true).getUnclippedBoundsInRoot().left.value

    @Test
    fun `my clans have no empty number column either`() {
        show(tab = ClanRankingTab.Mine, myClans = clans)
        val withNumbers = tagLeft("UKR")

        state = state.copy(sort = ClanSort.Pp)
        composeRule.waitForIdle()
        val withoutNumbers = tagLeft("UKR")
        assertTrue("$withoutNumbers, with numbers $withNumbers", withoutNumbers < withNumbers - 40f)
    }

    @Test
    fun `no empty number column when no row has a number`() {
        show(search = "a")
        val withNumbers = tagLeft("UKR")

        ranking = rankingOf(ClanSort.Pp, search = "a")
        composeRule.waitForIdle()
        val withoutNumbers = tagLeft("UKR")
        assertTrue("$withoutNumbers, with numbers $withNumbers", withoutNumbers < withNumbers - 40f)
    }

    @Test
    fun `loading rows are as high as clan rows`() = assertSkeletonHeight(fontScale = 1f)

    @Test
    fun `loading rows are as high as clan rows at a larger font`() = assertSkeletonHeight(fontScale = 1.3f)

    /** Блик заглушек бесконечный: ждать покоя нельзя. */
    private fun waitForSkeleton() = composeRule.waitUntil(timeoutMillis = 10_000) {
        composeRule.onAllNodes(hasContentDescription("Loading")).fetchSemanticsNodes().isNotEmpty()
    }

    /** Высота строки и заглушки совпадает: после загрузки список не сдвигается. */
    private fun assertSkeletonHeight(fontScale: Float) {
        show(fontScale = fontScale)
        val row = composeRule.onNodeWithText("CATT").getUnclippedBoundsInRoot()

        ranking = rankingOf(data = page(emptyList(), refresh = LoadState.Loading))
        waitForSkeleton()
        val block = composeRule.onNodeWithContentDescription("Loading").getUnclippedBoundsInRoot()
        val skeleton = (block.bottom - block.top - 8.dp * (SkeletonRows - 1)) / SkeletonRows

        assertEquals((row.bottom - row.top).value, skeleton.value, 0.1f)
    }

    @Test
    fun `values fit a narrow row at a larger font`() = assertValuesFit(fontScale = 1.3f)

    @Test
    fun `values fit a narrow row at the largest font`() = assertValuesFit(fontScale = 2f)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `values fit the narrowest screen`() = assertValuesFit(fontScale = 1f)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `values fit the narrowest screen at a larger font`() = assertValuesFit(fontScale = 1.3f)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `values fit the narrowest screen at the largest font`() = assertValuesFit(fontScale = 2f)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `sort menu stays inside the narrowest screen at the largest font`() {
        show(fontScale = 2f)

        val chip = composeRule.onNodeWithText("Sort by: Captured maps").getUnclippedBoundsInRoot()
        val label = composeRule.onNodeWithText("Sort by: Captured maps", useUnmergedTree = true)
        val text = label.getUnclippedBoundsInRoot()
        assertTrue("$chip", chip.left >= 16.dp && chip.right <= 304.dp)
        assertTrue("$text in $chip", text.right <= chip.right && text.bottom <= chip.bottom)
        val layouts = mutableListOf<TextLayoutResult>()
        label.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertTrue("label is cut", !layouts.single().hasVisualOverflow)
    }

    private fun assertValuesFit(fontScale: Float) {
        val big = SampleClans.ukr.copy(rank = 1234, pp = 3483219.66, playersCount = 12345)
        show(myClans = listOf(big), data = page(listOf(big)), fontScale = fontScale)
        val cases = ClanRankingTab.entries.flatMap { tab -> ClanSort.entries.map { sort -> tab to sort } }
        cases.forEach { (tab, sort) ->
            state = state.copy(tab = tab, sort = sort)
            ranking = rankingOf(sort, data = page(listOf(big)))
            composeRule.waitForIdle()
            val card = composeRule.onAllNodes(hasContentDescription(big.name, substring = true)).onFirst()
                .getUnclippedBoundsInRoot()
            val texts = composeRule.onAllNodes(
                hasText("players", substring = true) or hasText("pp", substring = true) or
                    hasText("#", substring = true) or hasText("%", substring = true),
                useUnmergedTree = true,
            )
            val nodes = texts.fetchSemanticsNodes()
            assertTrue("$tab $sort: no values", nodes.isNotEmpty())
            nodes.forEach { node ->
                val right = with(composeRule.density) { (node.positionInRoot.x + node.size.width).toDp() }
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                val text = layouts.single()
                val fits = text.multiParagraph.maxIntrinsicWidth <= text.size.width + 1
                assertTrue("$tab $sort: '${text.layoutInput.text}' is cut", fits)
                assertTrue("$tab $sort: '${text.layoutInput.text}' leaves the card", right <= card.right - 12.dp)
            }
        }
    }
}
