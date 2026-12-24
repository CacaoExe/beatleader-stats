package io.github.nahaichukplaton.blstats.feature.clans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClanIconTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `placeholder has the color of the other placeholders`() {
        composeRule.setContent {
            BlStatsTheme {
                // Без подложки в скруглённых углах виден светлый фон окна.
                Column(modifier = Modifier.background(Color.Black)) {
                    ClanIcon(iconUrl = null, size = 48.dp, modifier = Modifier.testTag("clan"))
                    MapCover(coverUrl = null, mapName = "", modifier = Modifier.testTag("cover"), size = 48.dp)
                }
            }
        }

        assertEquals(brightest("cover"), brightest("clan"))
    }

    /** Самый яркий пиксель картинки — цвет рисунка заглушки: фон под ним почти чёрный. */
    private fun brightest(tag: String): Color {
        val pixels = composeRule.onNodeWithTag(tag).captureToImage().toPixelMap()
        val colors = (0 until pixels.height).flatMap { y -> (0 until pixels.width).map { x -> pixels[x, y] } }
        return colors.maxBy { it.luminance() }
    }
}
