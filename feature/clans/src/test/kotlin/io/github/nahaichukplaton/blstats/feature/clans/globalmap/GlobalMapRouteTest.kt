package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val AfterDoubleTapTimeout = 1_000L

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class GlobalMapRouteTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val owner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }
    private val opened = mutableListOf<String>()

    @Test
    fun `tap that was confirmed after leaving the screen opens nothing`() {
        val oneMap = GlobalMap(
            points = listOf(SampleGlobalMap.point("map", SampleGlobalMap.luck.id)),
            clans = listOf(SampleGlobalMap.luck),
        )
        val viewModel = GlobalMapViewModel(FakeClanRepository(globalMap = oneMap), Dispatchers.Unconfined)
        composeRule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                BlStatsTheme { GlobalMapRoute(opened::add, onOpenClan = {}, viewModel = viewModel) }
            }
        }

        // Экран ушёл между нажатием и тем, как истекло ожидание второго.
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag(CaptureMapTag).performTouchInput { click() }
        composeRule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
        assertEquals(emptyList<String>(), opened)

        composeRule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        composeRule.onNodeWithTag(CaptureMapTag).performTouchInput { click() }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
        assertEquals(listOf("map"), opened)
    }
}
