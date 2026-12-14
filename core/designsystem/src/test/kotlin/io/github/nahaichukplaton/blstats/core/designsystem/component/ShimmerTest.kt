package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShimmerTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shimmerAnimatesWithoutRecomposingItsOwner() {
        var compositions = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                val shimmer = rememberShimmer()
                SideEffect { compositions++ }
                ShimmerBox(modifier = Modifier.size(24.dp), shimmer = shimmer)
            }
        }

        repeat(FRAMES) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.waitForIdle()

        // Блик бежит в фазе отрисовки: экран, который создал шиммер, не перекомпоновывается каждый кадр.
        assertEquals(1, compositions)
    }

    private companion object {
        const val FRAMES = 10
    }
}
