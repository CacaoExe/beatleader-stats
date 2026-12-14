package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkillTriangleTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `description names the three values with thousands separators`() {
        composeRule.setContent {
            BlStatsTheme {
                SkillTriangle(acc = 7116.78, tech = 901.18, pass = 934.32, modifier = Modifier.size(SIZE.dp))
            }
        }

        composeRule.onNodeWithContentDescription("Skill triangle: Acc 7,117 pp, Tech 901 pp, Pass 934 pp")
            .assertWidthIsEqualTo(SIZE.dp)
            .assertHeightIsEqualTo(SIZE.dp)
    }

    @Test
    fun `an explicit description replaces the default one`() {
        composeRule.setContent {
            BlStatsTheme {
                SkillTriangle(acc = 1.0, tech = 1.0, pass = 1.0, contentDescription = "custom")
            }
        }

        composeRule.onNodeWithContentDescription("custom").assertExists()
    }

    @Test
    fun `no description is set when the caller passes null`() {
        composeRule.setContent {
            BlStatsTheme {
                SkillTriangle(acc = 1.0, tech = 1.0, pass = 1.0, contentDescription = null)
            }
        }

        composeRule.onNodeWithContentDescription("Skill triangle", substring = true).assertDoesNotExist()
    }

    @Test
    fun `non-finite values are described as zero`() {
        composeRule.setContent {
            BlStatsTheme {
                SkillTriangle(acc = Double.NaN, tech = Double.POSITIVE_INFINITY, pass = Double.NEGATIVE_INFINITY)
            }
        }

        composeRule.onNodeWithContentDescription("Skill triangle: Acc 0 pp, Tech 0 pp, Pass 0 pp").assertExists()
    }

    @Test
    fun `growing recomposes neither the owner nor the triangle itself`() {
        var ownerCompositions = 0
        var triangleCompositions = 0
        // Модификатор материализуется внутри композиции SkillTriangle: так считаются её собственные пересборки.
        val counting = Modifier.composed {
            SideEffect { triangleCompositions++ }
            Modifier
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                SideEffect { ownerCompositions++ }
                SkillTriangle(
                    acc = 7116.78,
                    tech = 901.18,
                    pass = 934.32,
                    modifier = Modifier.size(SIZE.dp).then(counting),
                    showLabels = true,
                )
            }
        }

        repeat(FRAMES) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.waitForIdle()

        // Рост читается в фазе отрисовки, а флаг «уже показан» не читается в композиции: пересборок нет.
        assertEquals(1, ownerCompositions)
        assertEquals(1, triangleCompositions)
    }

    private companion object {
        const val SIZE = 96
        const val FRAMES = 50
    }
}
