package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClanRankingRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(averageRank: Double, sort: ClanSort = ClanSort.AverageRank) = composeRule.setContent {
        BlStatsTheme {
            ClanRankingRow(
                clan = SampleClans.catt.copy(averageRank = averageRank),
                sort = sort,
                number = null,
                numberWidth = null,
                onClick = {},
            )
        }
    }

    @Test
    fun `clan without an average rank shows only its players`() {
        show(averageRank = 0.0)

        composeRule.onNode(hasContentDescription("Cats, CATT, 12 players")).assertIsDisplayed()
        composeRule.onNodeWithText("12 players").assertIsDisplayed()
        composeRule.onAllNodesWithText("avg", substring = true).assertCountEquals(0)
    }

    @Test
    fun `clan with an average rank shows and reads it`() {
        show(averageRank = 9800.4)

        composeRule.onNode(hasContentDescription("Cats, CATT, Average rank: 9,800, 12 players")).assertIsDisplayed()
        composeRule.onNodeWithText("avg #9,800").assertIsDisplayed()
    }

    @Test
    fun `missing average rank does not matter in other sorts`() {
        show(averageRank = 0.0, sort = ClanSort.Pp)

        composeRule.onNode(hasContentDescription("Cats, CATT, 99,000.00pp, 12 players")).assertIsDisplayed()
    }
}
