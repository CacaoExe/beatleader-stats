package io.github.nahaichukplaton.blstats.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "xxhdpi")
class HomeTileGlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** У плитки свой слой рисования: он не должен обрезать свечение, выходящее за её границы. */
    @Test
    fun `tile glow is not clipped by the tile bounds`() {
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.testTag("backdrop").background(Color.Black).padding(Margin)) {
                    HomeTile(
                        title = "Tile",
                        iconRes = R.drawable.ic_home_leaderboard,
                        onClick = {},
                        modifier = Modifier.size(TileSize),
                    )
                }
            }
        }
        val pixels = composeRule.onNodeWithTag("backdrop").captureToImage().toPixelMap()
        val x = ((Margin - 2.dp).value * composeRule.density.density).toInt()

        assertNotEquals("no glow left of the tile", Color.Black, pixels[x, pixels.height / 2])
    }

    private companion object {
        val Margin = 10.dp
        val TileSize = 150.dp
    }
}
