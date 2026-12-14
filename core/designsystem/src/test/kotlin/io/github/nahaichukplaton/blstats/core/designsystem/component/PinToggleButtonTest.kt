package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinToggleButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(pinned: Boolean, onToggle: () -> Unit = {}) {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                PinToggleButton(
                    pinned = pinned,
                    onToggle = onToggle,
                    pinLabel = "Pin",
                    unpinLabel = "Unpin",
                )
            }
        }
    }

    @Test
    fun `shows unpin label on the toggle itself when pinned`() {
        show(pinned = true)

        composeRule.onNodeWithContentDescription("Unpin").assertIsDisplayed()
        composeRule.onNode(isToggleable(), useUnmergedTree = true).assert(hasContentDescription("Unpin"))
    }

    @Test
    fun `shows pin label on the toggle itself when not pinned`() {
        show(pinned = false)

        composeRule.onNodeWithContentDescription("Pin").assertIsDisplayed()
        composeRule.onNode(isToggleable(), useUnmergedTree = true).assert(hasContentDescription("Pin"))
    }

    @Test
    fun `click calls onToggle`() {
        var calls = 0
        show(pinned = false, onToggle = { calls++ })

        composeRule.onNodeWithContentDescription("Pin").performClick()

        assertEquals(1, calls)
    }

    // Анимация: pinned хранится в тесте, нажатие переключает его так же, как это делает экран.
    private var pinnedState by mutableStateOf(false)
    private val toggleState = PinToggleState()

    private fun showAnimated(initial: Boolean) {
        pinnedState = initial
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                PinToggleButton(
                    pinned = pinnedState,
                    onToggle = { pinnedState = !pinnedState },
                    pinLabel = "Pin",
                    unpinLabel = "Unpin",
                    modifier = Modifier.testTag("pin"),
                    state = toggleState,
                )
            }
        }
    }

    private fun scale() = composeRule.onNodeWithTag("pin").fetchSemanticsNode().config.getOrNull(PinScaleKey)!!()

    private fun rotation() = composeRule.onNodeWithTag("pin").fetchSemanticsNode().config.getOrNull(PinRotationKey)!!()

    /** Прокручивает кадры и возвращает экстремумы (min, max) значения [read]. */
    private fun sweep(read: () -> Float): Pair<Float, Float> {
        var min = read()
        var max = min
        repeat(60) {
            composeRule.mainClock.advanceTimeBy(16)
            val v = read()
            min = minOf(min, v)
            max = maxOf(max, v)
        }
        return min to max
    }

    @Test
    fun `no animation on first composition`() {
        showAnimated(initial = true)

        val (smin, smax) = sweep(::scale)
        val (rmin, rmax) = sweep(::rotation)

        assertEquals(1f, smin, 0f)
        assertEquals(1f, smax, 0f)
        assertEquals(0f, rmin, 0f)
        assertEquals(0f, rmax, 0f)
    }

    @Test
    fun `no animation when pinned changes without a tap`() {
        showAnimated(initial = false)

        pinnedState = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (_, smax) = sweep(::scale)
        pinnedState = false
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (rmin, _) = sweep(::rotation)
        val (_, smax2) = sweep(::scale)

        assertEquals(1f, smax, 0f)
        assertEquals(1f, smax2, 0f)
        assertEquals(0f, rmin, 0f)
    }

    @Test
    fun `tap on pin bounces the icon and settles at 1`() {
        showAnimated(initial = false)

        composeRule.onNodeWithTag("pin").performClick()
        val (_, smax) = sweep(::scale)

        assertTrue("max=$smax", smax > 1.1f)
        assertEquals(1f, scale(), 0.001f)
        assertEquals(0f, rotation(), 0.001f)
    }

    @Test
    fun `tap on unpin tilts the icon and returns to 0`() {
        showAnimated(initial = true)

        composeRule.onNodeWithTag("pin").performClick()
        val (rmin, _) = sweep(::rotation)

        assertTrue("min=$rmin", rmin < -10f)
        assertEquals(0f, rotation(), 0.001f)
        assertEquals(1f, scale(), 0.001f)
    }

    @Test
    fun `state armed from the undo path animates`() {
        showAnimated(initial = false)

        toggleState.arm(expectedPinned = true)
        Snapshot.sendApplyNotifications()
        pinnedState = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (_, smax) = sweep(::scale)

        assertTrue("max=$smax", smax > 1.1f)
    }

    @Test
    fun `animation plays once per arm`() {
        showAnimated(initial = false)
        toggleState.arm(expectedPinned = true)
        Snapshot.sendApplyNotifications()
        pinnedState = true
        Snapshot.sendApplyNotifications()
        sweep(::scale)

        pinnedState = false
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (rmin, _) = sweep(::rotation)

        assertEquals(0f, rmin, 0f)
    }

    private fun fill() = composeRule.onNodeWithTag("pin").fetchSemanticsNode().config.getOrNull(PinFillKey)!!()

    @Test
    fun `opposite tap during the animation ends at rest`() {
        showAnimated(initial = false)

        composeRule.onNodeWithTag("pin").performClick()
        composeRule.mainClock.advanceTimeBy(64)
        composeRule.onNodeWithTag("pin").performClick()
        sweep(::scale)

        assertEquals(1f, scale(), 0.001f)
        assertEquals(0f, rotation(), 0.001f)
        assertEquals(0f, fill(), 0.001f)
    }

    @Test
    fun `external change during the animation ends at rest`() {
        showAnimated(initial = true)

        composeRule.onNodeWithTag("pin").performClick()
        repeat(10) { if (rotation() == 0f) composeRule.mainClock.advanceTimeBy(16) }
        assertTrue(rotation() != 0f)
        pinnedState = true
        Snapshot.sendApplyNotifications()
        sweep(::rotation)

        assertEquals(1f, scale(), 0.001f)
        assertEquals(0f, rotation(), 0.001f)
        assertEquals(1f, fill(), 0.001f)
    }

    @Test
    fun `tap that does not change pinned leaves no stale arm`() {
        pinnedState = false
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                PinToggleButton(
                    pinned = pinnedState,
                    onToggle = {},
                    pinLabel = "Pin",
                    unpinLabel = "Unpin",
                    modifier = Modifier.testTag("pin"),
                    state = toggleState,
                )
            }
        }

        composeRule.onNodeWithTag("pin").performClick()
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(2000)
        pinnedState = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (_, smax) = sweep(::scale)

        assertEquals(1f, smax, 0f)
    }

    @Test
    fun `arm for the opposite value does not animate`() {
        showAnimated(initial = false)

        toggleState.arm(expectedPinned = false)
        Snapshot.sendApplyNotifications()
        pinnedState = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (_, smax) = sweep(::scale)

        assertEquals(1f, smax, 0f)
    }

    @Test
    fun `arm made while the button is absent does not animate its first composition`() {
        var visible by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                if (visible) {
                    PinToggleButton(
                        pinned = true,
                        onToggle = {},
                        pinLabel = "Pin",
                        unpinLabel = "Unpin",
                        modifier = Modifier.testTag("pin"),
                        state = toggleState,
                    )
                }
            }
        }

        toggleState.arm(expectedPinned = true)
        Snapshot.sendApplyNotifications()
        visible = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(100)
        val (_, smax) = sweep(::scale)

        assertEquals(1f, smax, 0f)
    }

    @Test
    fun `arm expires`() {
        showAnimated(initial = false)

        toggleState.arm(expectedPinned = true)
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(2000)
        pinnedState = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        val (_, smax) = sweep(::scale)

        assertEquals(1f, smax, 0f)
    }

    @Test
    fun `filled icon is fully visible when pinned and outline when unpinned`() {
        showAnimated(initial = false)

        composeRule.onNodeWithTag("pin").performClick()
        sweep(::scale)
        assertEquals(1f, fill(), 0.001f)

        composeRule.onNodeWithTag("pin").performClick()
        sweep(::scale)
        assertEquals(0f, fill(), 0.001f)
    }
}

@RunWith(RobolectricTestRunner::class)
class PinToggleButtonNoMotionTest {
    @get:Rule
    val composeRule = createComposeRule(effectContext = NoMotion)

    private object NoMotion : MotionDurationScale {
        override val scaleFactor: Float = 0f
    }

    @Test
    fun `animations off changes immediately without a bounce`() {
        var pinned by mutableStateOf(false)
        val state = PinToggleState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                PinToggleButton(
                    pinned = pinned,
                    onToggle = {},
                    pinLabel = "Pin",
                    unpinLabel = "Unpin",
                    modifier = Modifier.testTag("pin"),
                    state = state,
                )
            }
        }

        state.arm(expectedPinned = true)
        Snapshot.sendApplyNotifications()
        pinned = true
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeBy(16)
        composeRule.mainClock.advanceTimeBy(100)
        val config = composeRule.onNodeWithTag("pin").fetchSemanticsNode().config

        assertEquals(1f, config.getOrNull(PinScaleKey)!!(), 0f)
        assertEquals(0f, config.getOrNull(PinRotationKey)!!(), 0f)
        assertEquals(1f, config.getOrNull(PinFillKey)!!(), 0f)
    }
}
