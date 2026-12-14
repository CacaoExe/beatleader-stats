package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlStatsPlateTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Форма плиток срезает углы сильно, у карточек углов нет: по углу видно, чья форма применилась. */
    private val shapes = BlStatsShapes(
        buttonShape = SkewedShapes.buttonShape,
        buttonHorizontalPadding = SkewedShapes.buttonHorizontalPadding,
        segmentShape = SkewedShapes.segmentShape,
        tileShape = CutCornerShape(CutSize),
        cardShape = RoundedCornerShape(0.dp),
        cardContentInset = 0.dp,
    )

    private fun show(onClick: (() -> Unit)? = null) {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette, shapes = shapes) {
                Box(Modifier.background(Color.Black).size(BoxSize).testTag("backdrop")) {
                    BlStatsCard(modifier = Modifier.size(BoxSize), onClick = onClick) { Text("Plate") }
                }
            }
        }
    }

    private fun assertPlateUsesTileShape() {
        val pixels = composeRule.onNodeWithTag("backdrop").captureToImage().toPixelMap()
        assertEquals("corner is cut away by tileShape", Color.Black, pixels[1, 1])
        assertNotEquals("body is filled", Color.Black, pixels[pixels.width / 2, pixels.height / 2])
    }

    @Test
    fun `plain card takes the tile shape from the theme`() {
        show()

        assertPlateUsesTileShape()
    }

    @Test
    fun `clickable plain card takes the tile shape and handles clicks`() {
        var clicks = 0
        show(onClick = { clicks++ })

        assertPlateUsesTileShape()
        composeRule.onNodeWithText("Plate").performClick()
        assertEquals(1, clicks)
    }

    private companion object {
        val BoxSize = 100.dp
        val CutSize = 40.dp
    }
}
