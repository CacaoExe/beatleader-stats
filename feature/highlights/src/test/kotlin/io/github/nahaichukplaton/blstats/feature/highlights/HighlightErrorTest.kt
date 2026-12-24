package io.github.nahaichukplaton.blstats.feature.highlights

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val Message = "Could not find the preview point. Check your connection and try again."

/** Ошибка вместо просмотрщика: «Retry» достижима на низком экране, а на обычном блок стоит по центру. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h800dp")
class HighlightErrorTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<HighlightEvent>()

    private fun show(size: DpSize, fontScale: Float) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    Box(Modifier.size(size)) {
                        HighlightScreen(
                            state = HighlightUiState(ReplayState.Unavailable(DataError.Network)),
                            onEvent = events::add,
                            onOpenInBrowser = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `retry is reachable on a low screen at font scale 2`() {
        val screen = DpSize(480.dp, 200.dp)
        show(screen, fontScale = 2f)

        composeRule.onNodeWithText("Retry").performScrollTo()
        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        assertTrue("Retry ends at ${retry.bottom}", retry.bottom <= screen.height)
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<HighlightEvent>(HighlightEvent.Retry), events)
    }

    @Test
    fun `the error stays in the middle in portrait`() {
        val screen = DpSize(393.dp, 700.dp)
        show(screen, fontScale = 1f)

        val top = composeRule.onNodeWithText(Message).getUnclippedBoundsInRoot().top
        val bottom = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot().bottom
        // Границы текста кнопки уже её рамки, поэтому середина блока смещена на её внутренний отступ.
        assertEquals(screen.height.value / 2, (top.value + bottom.value) / 2, 12f)
    }
}
