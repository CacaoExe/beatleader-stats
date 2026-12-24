package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Настоящий Route на фейках; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
class ScoreDetailsRouteTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `player row leads to the author of the score`() {
        val score = SampleData.scores.first()
        val opened = mutableListOf<String>()
        val viewModel = ScoreDetailsViewModel(
            SavedStateHandle(mapOf(ScoreDetailsDestination.ARG_SCORE_ID to score.id)),
            FakeScoreRepository(),
            FakePlayerRepository(),
        )
        composeRule.setContent {
            BlStatsTheme {
                ScoreDetailsRoute(
                    onOpenHighlight = { _, _ -> },
                    onOpenMapLeaderboard = {},
                    onOpenPlayer = opened::add,
                    viewModel = viewModel,
                )
            }
        }

        composeRule.onNodeWithTag(ScorePlayerTag).performClick()

        assertEquals(listOf(score.playerId), opened)
    }
}
