package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.scores.navigation.MapLeaderboardDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.navigateToScoreDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Путь «лидерборд карты → скор → назад» на настоящем Route; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class MapLeaderboardNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val board = MapLeaderboard(
        id = "demo1",
        map = SampleData.maps.first(),
        difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
        totalPlays = 60,
    )

    private val entries = (1..60).map { rank ->
        LeaderboardEntry(
            scoreId = 1000L + rank,
            rank = rank,
            player = SampleData.bob.copy(id = "player-$rank", name = "Player $rank", country = ""),
            accuracy = 0.97,
            pp = 300.0,
            fullCombo = true,
            missedNotes = 0,
            badCuts = 0,
            postedAt = Instant.EPOCH,
        )
    }

    private val openedPlayers = mutableListOf<String>()
    private lateinit var navController: NavHostController

    private fun start() {
        val viewModel = MapLeaderboardViewModel(
            SavedStateHandle(mapOf(MapLeaderboardDestination.ARG_LEADERBOARD_ID to board.id)),
            FakeMapLeaderboardRepository(board, entries),
            FakeScoreRepository(),
            FakePlayerRepository(),
            FakeMyProfileRepository(),
        )
        composeRule.setContent {
            navController = rememberNavController()
            BlStatsTheme {
                NavHost(navController, startDestination = MapLeaderboardDestination(board.id)) {
                    composable<MapLeaderboardDestination> {
                        MapLeaderboardRoute(
                            onOpenPlayer = openedPlayers::add,
                            onOpenScore = { navController.navigateToScoreDetails(it) },
                            viewModel = viewModel,
                        )
                    }
                    composable<ScoreDetailsDestination> {}
                }
            }
        }
    }

    @Test
    fun `avatar leads to the player`() {
        start()

        composeRule.onNodeWithContentDescription("Open profile of Player 1").performClick()

        assertEquals(listOf("player-1"), openedPlayers)
    }

    @Test
    fun `back from a score returns to the same place of the leaderboard`() {
        start()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Player 40"))
        val before = topOf("Player 40")

        composeRule.onNodeWithText("Player 40").performClick()

        composeRule.runOnIdle {
            val top = checkNotNull(navController.currentBackStackEntry)
            assertTrue(top.destination.hasRoute<ScoreDetailsDestination>())
            assertEquals(ScoreDetailsDestination(1040), top.toRoute<ScoreDetailsDestination>())
            navController.popBackStack()
        }
        composeRule.onNodeWithText("Player 40").assertIsDisplayed()
        assertEquals(before, topOf("Player 40"), 0.5f)
    }

    private fun topOf(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
}
