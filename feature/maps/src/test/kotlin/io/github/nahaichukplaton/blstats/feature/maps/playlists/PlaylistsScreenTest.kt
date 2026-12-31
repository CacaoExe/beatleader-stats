package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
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
class PlaylistsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<FeaturedPlaylist>()
    private var shapes by mutableStateOf(AllShapes.first())

    private val pack = SampleData.featuredPlaylists.first().copy(id = 1, title = "Pack", owner = "Team", mapCount = 165)
    private val single =
        pack.copy(id = 2, title = "2025 Beasties: Community Choice", owner = "BeastSaber", mapCount = 1)

    private fun show(playlists: Flow<PagingData<FeaturedPlaylist>>, fontScale: Float = 1f) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) {
                    PlaylistsScreen(playlists = playlists.collectAsLazyPagingItems(), onOpen = { opened += it })
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun waitForText(text: String) = composeRule.waitUntil(timeoutMillis = 10_000) {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `row shows the playlist and opens it`() {
        show(loaded(listOf(pack, single)))

        listOf("Pack", "by Team", "165 maps", "1 map").forEach {
            composeRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Pack").performClick()

        assertEquals(listOf(pack), opened)
    }

    @Test
    fun `playlist without an owner has no empty line`() {
        show(loaded(listOf(pack.copy(owner = ""))))

        composeRule.onNodeWithText("165 maps").assertIsDisplayed()
        composeRule.onNodeWithText("by", substring = true).assertDoesNotExist()
    }

    @Test
    fun `first load shows skeletons`() {
        show(loading())

        composeRule.onNode(hasContentDescription("Loading")).assertIsDisplayed()
    }

    @Test
    fun `no playlists says so`() {
        show(loaded(emptyList()))

        composeRule.onNodeWithText("No playlists yet").assertIsDisplayed()
    }

    @Test
    fun `retry after an error loads the playlists`() {
        show(failedOnce(DataError.Network, listOf(pack)))
        waitForText("Retry")

        composeRule.onNodeWithText("Retry").performClick()

        waitForText("Pack")
    }

    /**
     * Почти у всех избранных плейлистов название в одну строку, поэтому заглушка повторяет такую строку, а длинное
     * название добавляет к высоте ровно одну строку текста.
     */
    @Test
    fun `skeleton is as high as a usual row and a long name adds one line`() {
        var titleLine = 0f
        composeRule.setContent {
            BlStatsTheme {
                titleLine = with(LocalDensity.current) { MaterialTheme.typography.titleMedium.lineHeight.toDp().value }
                // Как в списке на экране 393 dp: минус отступы по 16 dp.
                Column(Modifier.width(361.dp)) {
                    PlaylistRow(pack, onClick = {}, modifier = Modifier.testTag("usual"))
                    PlaylistRow(single, onClick = {}, modifier = Modifier.testTag("long"))
                    PlaylistRowSkeleton(rememberShimmer(), Modifier.testTag("skeleton"))
                }
            }
        }

        val (usual, long, skeleton) = listOf("usual", "long", "skeleton").map {
            val bounds = composeRule.onNode(hasTestTag(it), useUnmergedTree = true).getBoundsInRoot()
            (bounds.bottom - bounds.top).value
        }
        assertEquals(usual, skeleton, 1f)
        assertEquals(usual + titleLine, long, 1f)
    }

    @Test
    fun `similar names are told apart in every shape`() = namesAreWhole(AllShapes, fontScale = 1f)

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun `similar names are told apart at a slightly larger font`() = namesAreWhole(AllShapes.take(1), fontScale = 1.3f)

    private fun namesAreWhole(allShapes: List<BlStatsShapes>, fontScale: Float) {
        val runnerUps = pack.copy(id = 3, title = "2025 Beasties: Runner-Ups")
        show(loaded(listOf(runnerUps, single)), fontScale)

        allShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            listOf(runnerUps.title, single.title).forEach { composeRule.assertNotCut(it) }
        }
    }

    @Test
    fun `a very long name takes no more than two lines`() {
        val title = "word ".repeat(40).trim()
        show(loaded(listOf(pack.copy(title = title))))

        assertEquals(2, layoutOf(title).lineCount)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with a large font`() {
        show(loaded(listOf(pack, single)), fontScale = 2f)

        AllShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(single.title))
            listOf(single.title, "by BeastSaber", "1 map").forEach {
                composeRule.assertNotCut(it)
                assertWordsAreWhole(it)
            }
        }
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    /** Слово шире столбца переносится посередине: ничего не обрезано, но читать нельзя. */
    private fun assertWordsAreWhole(text: String) {
        val layout = layoutOf(text)
        (0 until layout.lineCount - 1).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue("'$text' is torn at $end", text[end - 1].isWhitespace())
        }
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp")
    fun `retry is reachable in landscape with a large font`() {
        show(failed(DataError.Network), fontScale = 2f)

        composeRule.onNodeWithText("Retry").performScrollTo().assertIsDisplayed()
    }
}
