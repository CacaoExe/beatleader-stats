package io.github.nahaichukplaton.blstats.feature.maps.component

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Источник страниц по ключу: первая загрузка страниц из [failFirst] падает, страницы из [gates] ждут сигнала. */
private class ScriptedSource(
    private val pages: List<List<String>>,
    private val failFirst: Set<Int> = emptySet(),
    private val gates: Map<Int, CompletableDeferred<Unit>> = emptyMap(),
) : PagingSource<Int, String>() {
    private val failed = mutableSetOf<Int>()

    override fun getRefreshKey(state: PagingState<Int, String>): Int? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, String> {
        val key = params.key ?: 0
        gates[key]?.await()
        if (key in failFirst && failed.add(key)) return LoadResult.Error(DataErrorException(DataError.Network))
        return LoadResult.Page(
            data = pages.getOrElse(key) { emptyList() },
            prevKey = null,
            nextKey = if (key + 1 < pages.size) key + 1 else null,
        )
    }
}

@RunWith(RobolectricTestRunner::class)
class PagedListTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(source: ScriptedSource) {
        composeRule.setContent {
            BlStatsTheme {
                val items = Pager(
                    config = PagingConfig(
                        pageSize = 2,
                        initialLoadSize = 2,
                        prefetchDistance = 1,
                        enablePlaceholders = false,
                    ),
                    pagingSourceFactory = { source },
                ).flow.collectAsLazyPagingItems()
                val retryHold = rememberRetryHold(items)
                LazyColumn {
                    pagedRows(
                        items = items,
                        prefix = "test",
                        key = { it },
                        retryHold = retryHold,
                        emptyTitle = { "Nothing here" },
                        emptyDescription = { "Come back later" },
                        skeleton = { Text("skeleton") },
                        row = { Text("row $it") },
                    )
                }
            }
        }
    }

    private fun waitForText(text: String) =
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun `empty list shows the empty state`() {
        show(ScriptedSource(pages = listOf(emptyList())))

        waitForText("Nothing here")
        composeRule.onNodeWithText("Come back later").assertExists()
        composeRule.onAllNodesWithText("skeleton").assertCountEquals(0)
    }

    @Test
    fun `first load shows skeleton rows`() {
        val gate = CompletableDeferred<Unit>()
        show(ScriptedSource(pages = listOf(listOf("a")), gates = mapOf(0 to gate)))

        // Заглушки скрыты от TalkBack за одним описанием, поэтому считаем их в несмёрженном дереве.
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("skeleton", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("skeleton", useUnmergedTree = true).assertCountEquals(6)
        gate.complete(Unit)
    }

    @Test
    fun `first load announces one description and hides the skeletons from TalkBack`() {
        val gate = CompletableDeferred<Unit>()
        show(ScriptedSource(pages = listOf(listOf("a")), gates = mapOf(0 to gate)))

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodes(hasContentDescription("Loading")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodes(hasContentDescription("Loading")).assertCountEquals(1)
        composeRule.onAllNodesWithText("skeleton").assertCountEquals(0)
        gate.complete(Unit)

        waitForText("row a")
        composeRule.onAllNodes(hasContentDescription("Loading")).assertCountEquals(0)
    }

    @Test
    fun `refresh error shows retry and a retry loads the rows`() {
        show(ScriptedSource(pages = listOf(listOf("a", "b")), failFirst = setOf(0)))

        waitForText("Retry")
        composeRule.onAllNodesWithText("row a").assertCountEquals(0)
        composeRule.onNodeWithText("Retry").performClick()

        waitForText("row a")
        composeRule.onNodeWithText("row b").assertExists()
        composeRule.onAllNodesWithText("Retry").assertCountEquals(0)
    }

    @Test
    fun `append error keeps the rows and a retry loads the next page`() {
        show(ScriptedSource(pages = listOf(listOf("a", "b"), listOf("c", "d")), failFirst = setOf(1)))

        waitForText("Retry")
        composeRule.onNodeWithText("row a").assertExists()
        composeRule.onAllNodesWithText("row c").assertCountEquals(0)
        composeRule.onNodeWithText("Retry").performClick()

        waitForText("row c")
        composeRule.onNodeWithText("row d").assertExists()
        composeRule.onAllNodesWithText("Retry").assertCountEquals(0)
    }

    @Test
    fun `append loading shows a progress indicator under the rows`() {
        val gate = CompletableDeferred<Unit>()
        show(ScriptedSource(pages = listOf(listOf("a", "b"), listOf("c")), gates = mapOf(1 to gate)))

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodes(progress).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("row a").assertExists()
        composeRule.onAllNodesWithText("skeleton").assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription("Loading more")).assertCountEquals(1)
        composeRule.onAllNodes(hasContentDescription("Loading")).assertCountEquals(0)
        gate.complete(Unit)

        waitForText("row c")
        composeRule.onAllNodes(progress).assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription("Loading more")).assertCountEquals(0)
    }

    @Test
    fun `retry shows the skeletons long enough to notice`() {
        show(ScriptedSource(pages = listOf(listOf("a")), failFirst = setOf(0)))
        waitForText("Retry")
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithText("Retry").performClick()
        composeRule.mainClock.advanceTimeBy(RetryHoldMillis * 3 / 4)
        composeRule.onAllNodesWithText("skeleton", useUnmergedTree = true).assertCountEquals(6)
        composeRule.onAllNodesWithText("row a").assertCountEquals(0)

        composeRule.mainClock.advanceTimeBy(RetryHoldMillis)
        composeRule.onNodeWithText("row a").assertExists()
        composeRule.onAllNodesWithText("skeleton", useUnmergedTree = true).assertCountEquals(0)
    }
}
