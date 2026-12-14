package io.github.nahaichukplaton.blstats.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.PressScaleKey
import io.github.nahaichukplaton.blstats.core.designsystem.component.PressedScale
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeTilePressTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun scale() = composeRule.onNodeWithTag("tile").fetchSemanticsNode().config[PressScaleKey]()

    @Test
    fun `tile shrinks while pressed and returns on release`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                HomeTile(
                    title = "Tile",
                    iconRes = R.drawable.ic_home_leaderboard,
                    onClick = {},
                    modifier = Modifier.testTag("tile"),
                )
            }
        }

        composeRule.onNodeWithTag("tile").performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1000L)
        assertEquals(PressedScale, scale(), 0.002f)

        composeRule.onNodeWithTag("tile").performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(1000L)
        assertEquals(1f, scale(), 0.002f)
    }
}
