package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Меряем ширину и высоту текста подписей: без нативной графики Robolectric меряет текст фиктивно.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SkillTriangleFrameTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Стороны треугольника на холсте 100 x 96 dp с подписями при заданных масштабах шрифта системы (в dp). */
    private fun sidesAt(vararg fontScales: Float): List<Float> {
        val sides = mutableListOf<Float>()
        composeRule.setContent {
            val base = LocalDensity.current
            fontScales.forEach { fontScale ->
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                    BlStatsTheme {
                        val density = LocalDensity.current
                        val measurer = rememberTextMeasurer()
                        val style = MaterialTheme.typography.labelSmall
                        val labels = measureSkillLabels(measurer, listOf("Tech", "Acc", "Pass"), style, density)
                        val frame = with(density) {
                            skillTriangleFrame(100.dp.toPx(), 96.dp.toPx(), labels, 2.dp.toPx())
                        }
                        sides += frame.side / density.density
                    }
                }
            }
        }
        composeRule.waitForIdle()
        return sides
    }

    @Test
    fun `a large system font does not shrink the triangle`() {
        val (normal, large) = sidesAt(1f, 2f)

        assertTrue("normal side $normal must be sensible", normal > 60f)
        assertTrue("side at 2.0 ($large) must be at least 80% of $normal", large >= normal * 0.8f)
    }

    @Test
    fun `label padding stays within a quarter of the canvas`() {
        var side = -1f
        composeRule.setContent {
            BlStatsTheme {
                val measurer = rememberTextMeasurer()
                val labels = measureSkillLabels(
                    measurer,
                    listOf("Tech", "Acc", "Pass"),
                    MaterialTheme.typography.labelSmall,
                    LocalDensity.current,
                )
                // Холст в 40 px: подписи выше четверти холста не должны выжимать треугольник в ноль.
                side = skillTriangleFrame(100f, 40f, labels, 2f).side
            }
        }
        composeRule.waitForIdle()

        assertTrue("side $side must stay positive on a small canvas", side >= 40f * 0.5f / SkillTriangleHeight - 0.5f)
    }
}
