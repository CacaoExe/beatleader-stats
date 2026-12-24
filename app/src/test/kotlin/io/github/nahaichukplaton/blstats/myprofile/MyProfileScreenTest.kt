package io.github.nahaichukplaton.blstats.myprofile

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.assertNotCut
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val EmptyText = "Find yourself in the Leaderboard and tap the pin icon on the profile screen."

@RunWith(RobolectricTestRunner::class)
class MyProfileScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "w320dp-h360dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the empty screen scrolls to the button on a small screen with the largest font`() {
        val events = mutableListOf<MyProfileEvent>()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                BlStatsTheme { MyProfileScreen(state = MyProfileUiState.NotPinned, onEvent = { events += it }) }
            }
        }

        listOf("No profile pinned", EmptyText, "Find a player").forEach(composeRule::assertNotCut)
        composeRule.onNodeWithText("Find a player").performClick()

        assertEquals(listOf<MyProfileEvent>(MyProfileEvent.FindPlayer), events)
    }
}
