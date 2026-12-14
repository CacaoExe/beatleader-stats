package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkeletonListTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `shows the requested number of rows`() {
        composeRule.setContent {
            BlStatsTheme {
                SkeletonList(count = ROWS, contentDescription = null) { shimmer ->
                    ShimmerBox(modifier = Modifier.size(24.dp).testTag(RowTag), shimmer = shimmer)
                }
            }
        }

        composeRule.onAllNodesWithTag(RowTag).assertCountEquals(ROWS)
    }

    @Test
    fun `announces one description for the whole block`() {
        composeRule.setContent {
            BlStatsTheme {
                SkeletonList(count = ROWS, contentDescription = "Loading scores") { shimmer ->
                    ShimmerBox(modifier = Modifier.size(24.dp).testTag(RowTag), shimmer = shimmer)
                }
            }
        }

        composeRule.onNodeWithContentDescription("Loading scores").assertIsDisplayed()
        // Сами заглушки в дереве доступности скрыты: описание одно на блок.
        composeRule.onAllNodes(hasTestTag(RowTag)).assertCountEquals(0)
    }

    @Test
    fun `all rows get the same shimmer`() {
        val seen = mutableSetOf<Shimmer>()
        composeRule.setContent {
            BlStatsTheme {
                SkeletonList(count = ROWS, contentDescription = null) { shimmer ->
                    seen += shimmer
                    ShimmerBox(modifier = Modifier.size(24.dp), shimmer = shimmer)
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(1, seen.size)
    }

    private companion object {
        const val ROWS = 4
        const val RowTag = "skeleton-row"
    }
}
