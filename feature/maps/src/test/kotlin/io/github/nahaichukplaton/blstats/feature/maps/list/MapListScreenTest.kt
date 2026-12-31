package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.lifecycle.SavedStateHandle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.data.repository.MapCatalogRepository
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.MapListFilter
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.feature.maps.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.maps.component.RetryHoldMillis
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Список на настоящей ViewModel; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h851dp")
class MapListScreenTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val opened = mutableListOf<BeatMap>()

    private fun start(
        catalog: MapCatalogRepository = FakeMapCatalogRepository(),
        section: MapListSection = MapListSection.Ranked,
        fontScale: Float = 1f,
    ) {
        val viewModel = MapListViewModel(
            SavedStateHandle(mapOf(MapListDestination.ARG_SECTION to section.name)),
            catalog,
            FakeListPreferencesRepository(),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme { MapListRoute(onOpenMap = { opened += it }, viewModel = viewModel) }
            }
        }
        composeRule.waitForIdle()
    }

    private fun thumb(name: String): SemanticsNodeInteraction = composeRule.onNode(hasContentDescription(name))

    private fun state(node: SemanticsNodeInteraction): String? =
        node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun `tapping a map opens its page`() {
        start()

        composeRule.onNodeWithText(SampleData.beatMaps[1].info.name).performClick()

        assertEquals(listOf(SampleData.beatMaps[1]), opened)
    }

    @Test
    fun `only ranked maps have the star filter and the star sort`() {
        start(section = MapListSection.Curated)

        composeRule.onAllNodesWithText("Any stars", substring = true).assertCountEquals(0)
        composeRule.onNodeWithText("Sort by: Newest").performClick()
        composeRule.onNodeWithText("Plays").assertIsDisplayed()
        composeRule.onAllNodesWithText("Stars").assertCountEquals(0)
    }

    @Test
    fun `the star card opens from the chip and closes again`() {
        start()
        composeRule.onAllNodesWithText("Reset").assertCountEquals(0)

        composeRule.onNodeWithText("★ Any stars").performClick()
        composeRule.onNodeWithText("Reset").assertIsDisplayed().assertIsNotEnabled()
        assertEquals("Expanded", state(composeRule.onNodeWithText("★ Any stars")))

        composeRule.onNodeWithText("★ Any stars").performClick()
        composeRule.onAllNodesWithText("Reset").assertCountEquals(0)
        assertEquals("Collapsed", state(composeRule.onNodeWithText("★ Any stars")))
    }

    @Test
    fun `both ends of the slider are named, read stars and filter the list`() {
        val catalog = FakeMapCatalogRepository()
        start(catalog)
        composeRule.onNodeWithText("★ Any stars").performClick()
        assertEquals("0.0", state(thumb("Range start")))
        assertEquals("15.0", state(thumb("Range end")))

        thumb("Range start").performSemanticsAction(SemanticsActions.SetProgress) { it(8f) }
        composeRule.waitForIdle()
        assertEquals(MapListFilter(starsFrom = 8.0), catalog.mapQueries.last().filter)
        composeRule.onNodeWithText("★ 8+").assertIsDisplayed()

        composeRule.onNode(hasContentDescription("Star filter: 8 and more") and !hasText("★ 8+")).assertExists()

        val end = thumb("Range end").fetchSemanticsNode().id
        thumb("Range end").performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        composeRule.waitForIdle()
        assertEquals(MapListFilter(starsFrom = 8.0, starsTo = 10.0), catalog.mapQueries.last().filter)
        composeRule.onNodeWithText("★ 8–10").assertIsDisplayed()
        assertEquals("8.0", state(thumb("Range start")))
        assertEquals("10.0", state(thumb("Range end")))
        // Новый список не пересоздаёт ползунок: фокус TalkBack остаётся на бегунке.
        assertEquals(end, thumb("Range end").fetchSemanticsNode().id)

        composeRule.onNodeWithText("Reset").performClick()
        composeRule.waitForIdle()
        assertEquals(MapListFilter(), catalog.mapQueries.last().filter)
        composeRule.onNodeWithText("★ Any stars").assertIsDisplayed()
    }

    @Test
    fun `error offers a retry and does not block another search`() {
        val catalog = FakeMapCatalogRepository().apply { error = DataError.Network }
        start(catalog)

        composeRule.onNodeWithText("Retry").assertIsDisplayed()
        // Поиск и сортировка остаются: другой запрос может получиться.
        composeRule.onNodeWithText("Sort by: Newest").assertIsDisplayed()
        catalog.error = null
        composeRule.onNode(hasSetTextAction()).performTextInput("neon")
        composeRule.onNode(hasSetTextAction()).performImeAction()

        composeRule.waitForIdle()
        composeRule.onNodeWithText(SampleData.beatMaps[0].info.name).assertIsDisplayed()
    }

    @Test
    fun `search key repeats the failed search of the same text`() {
        // Фейк отдаёт готовую страницу, и `retry` у неё ничего не делает: здесь нужен настоящий источник страниц.
        var fails = true
        var requests = 0
        val catalog = object : MapCatalogRepository by FakeMapCatalogRepository() {
            override fun observeMaps(section: MapListSection, sort: MapListSort, filter: MapListFilter) = Pager(
                config = PagingConfig(pageSize = 30),
                pagingSourceFactory = {
                    object : PagingSource<Int, BeatMap>() {
                        override fun getRefreshKey(state: PagingState<Int, BeatMap>): Int? = null

                        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, BeatMap> {
                            requests++
                            return if (fails) {
                                LoadResult.Error(DataErrorException(DataError.Network))
                            } else {
                                LoadResult.Page(SampleData.beatMaps, prevKey = null, nextKey = null)
                            }
                        }
                    }
                },
            ).flow
        }
        start(catalog)
        composeRule.onNode(hasSetTextAction()).performTextInput("neon")
        composeRule.onNode(hasSetTextAction()).performImeAction()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Retry").assertIsDisplayed()
        fails = false
        requests = 0

        composeRule.onNode(hasSetTextAction()).performImeAction()
        // Заглушки после повтора держатся ещё немного.
        composeRule.mainClock.advanceTimeBy(RetryHoldMillis * 2)
        composeRule.waitForIdle()

        composeRule.onNodeWithText(SampleData.beatMaps[0].info.name).assertIsDisplayed()
        assertEquals(1, requests)
    }

    @Test
    fun `while searching the sort gives way to the order of the server and comes back`() {
        val catalog = FakeMapCatalogRepository()
        start(catalog, section = MapListSection.Curated)
        composeRule.onNodeWithText("Sort by: Newest").performClick()
        composeRule.onNodeWithText("Plays").performClick()
        composeRule.onAllNodesWithText("Best matches first").assertCountEquals(0)

        composeRule.onNode(hasSetTextAction()).performTextInput("neon")
        composeRule.onNodeWithText("Best matches first").assertIsDisplayed()
        composeRule.onAllNodesWithText("Sort by", substring = true).assertCountEquals(0)

        composeRule.onNode(hasSetTextAction()).performTextClearance()
        composeRule.onNodeWithText("Sort by: Plays").assertIsDisplayed()
        composeRule.onAllNodesWithText("Best matches first").assertCountEquals(0)
        assertEquals(MapListSort.Plays, catalog.mapQueries.last().sort)
    }

    @Test
    fun `empty search says what was not found`() {
        start(FakeMapCatalogRepository(maps = emptyList(), playlistMaps = emptyMap()))
        composeRule.onNodeWithText("No maps yet").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction()).performTextInput("neon")
        composeRule.onNode(hasSetTextAction()).performImeAction()

        composeRule.onNodeWithText("No maps found").assertIsDisplayed()
        composeRule.onNodeWithText("Nothing matches “neon”", substring = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp")
    fun `rows are reachable in landscape with a large font and the open filter`() {
        start(fontScale = 2f)
        composeRule.onNodeWithText("★ Any stars").performClick()

        val last = SampleData.beatMaps.last().info.name
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(last))

        composeRule.onNodeWithText(last).assertIsDisplayed().performClick()
        assertTrue(opened.isNotEmpty())
    }
}
