package io.github.nahaichukplaton.blstats.feature.scores

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.scores.board.LeaderboardHeader
import io.github.nahaichukplaton.blstats.feature.scores.board.MapLeaderboardEvent
import io.github.nahaichukplaton.blstats.feature.scores.board.MapLeaderboardScreen
import io.github.nahaichukplaton.blstats.feature.scores.board.MapLeaderboardUiState
import io.github.nahaichukplaton.blstats.feature.scores.details.PlayerState
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreDetailsEvent
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreDetailsScreen
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreDetailsUiState
import io.github.nahaichukplaton.blstats.feature.scores.details.ScoreState
import io.github.nahaichukplaton.blstats.feature.scores.details.StatsState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val Badge = "Expert+ · 10.20★"
private const val LargeFont = 2f

/** Место между панелями приложения в альбомной ориентации. */
private val Landscape = DpSize(780.dp, 225.dp)
private val Portrait = DpSize(393.dp, 700.dp)
private val Narrow = DpSize(320.dp, 560.dp)

/** Экраны скора и лидерборда карты там, где места мало: низкий экран, узкий экран, крупный шрифт. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h800dp")
class NarrowScreensTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true)

    // Состояния загрузки заданы явно: иначе пустой список считался бы загружающимся и мерцал бесконечно.
    private val idle = LoadState.NotLoading(endOfPaginationReached = true)
    private val entries =
        MutableStateFlow(PagingData.empty<LeaderboardEntry>(sourceLoadStates = LoadStates(idle, idle, idle)))

    private fun show(size: DpSize, fontScale: Float, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme { Box(Modifier.size(size)) { content() } }
            }
        }
    }

    @Composable
    private fun Board(header: LeaderboardHeader, onEvent: (MapLeaderboardEvent) -> Unit = {}) = MapLeaderboardScreen(
        state = MapLeaderboardUiState(header = header),
        entries = entries.collectAsLazyPagingItems(),
        onEvent = onEvent,
    )

    @Composable
    private fun Details(score: ScoreState, onEvent: (ScoreDetailsEvent) -> Unit = {}) = ScoreDetailsScreen(
        state = ScoreDetailsUiState(
            score = score,
            stats = StatsState.Unavailable,
            player = PlayerState.Loaded(SampleData.alice),
        ),
        onEvent = onEvent,
    )

    private fun assertRetryReachable() {
        composeRule.onNodeWithText("Retry").performScrollTo()
        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        assertTrue("Retry ends at ${retry.bottom}", retry.bottom <= Landscape.height)
        composeRule.onNodeWithText("Retry").performClick()
    }

    /** Значок разбит на название и звёзды, обе строки видны целиком. */
    private fun assertStarsOnSecondLine() {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(Badge, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals("Expert+\n10.20★", layout.layoutInput.text.text)
        repeat(layout.lineCount) { line ->
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("line $line needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        }
    }

    @Test
    fun `retry of the map leaderboard is reachable in landscape at font scale 2`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(Landscape, LargeFont) { Board(LeaderboardHeader.Failed(DataError.Network), events::add) }

        assertRetryReachable()
        assertEquals(listOf<MapLeaderboardEvent>(MapLeaderboardEvent.Retry), events)
    }

    @Test
    fun `the map leaderboard error stays at the top in portrait`() {
        show(Portrait, fontScale = 1f) { Board(LeaderboardHeader.Failed(DataError.Network)) }

        assertTrue(composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot().bottom < Portrait.height / 2)
    }

    @Test
    fun `retry of the score is reachable in landscape at font scale 2`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        show(Landscape, LargeFont) { Details(ScoreState.Failed(DataError.Network), events::add) }

        assertRetryReachable()
        assertEquals(listOf<ScoreDetailsEvent>(ScoreDetailsEvent.Retry), events)
    }

    @Test
    fun `the score error stays in the middle in portrait`() {
        show(Portrait, fontScale = 1f) { Details(ScoreState.Failed(DataError.Network)) }

        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        // Кнопка — последняя в блоке, стоящем по центру экрана, поэтому она чуть ниже середины.
        val middle = Portrait.height / 2
        assertTrue("Retry is at ${retry.top}", retry.top > middle && retry.bottom < middle + 100.dp + retry.height)
    }

    @Test
    fun `stars of the map leaderboard move to their own line on 320dp at font scale 2`() {
        val board = MapLeaderboard("demo1", SampleData.maps.first(), difficulty, totalPlays = 1234)
        show(Narrow, LargeFont) { Board(LeaderboardHeader.Loaded(board)) }

        assertStarsOnSecondLine()
    }

    @Test
    fun `stars of the score move to their own line on 320dp at font scale 2`() {
        show(Narrow, LargeFont) { Details(ScoreState.Loaded(SampleData.scores.first().copy(difficulty = difficulty))) }

        assertStarsOnSecondLine()
    }
}
