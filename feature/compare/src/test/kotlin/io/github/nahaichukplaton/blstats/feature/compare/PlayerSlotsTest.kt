package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

private const val RowTag = "slots_row"
private const val HALF_TURN_DEGREES = 180f
private const val HALF = 2
private const val HALF_PHASE = 0.5f
private const val POSITION_TOLERANCE_PX = 1f
private const val ORBIT_TOLERANCE_PX = 2f
private const val ANGLE_TOLERANCE_DEGREES = 0.5f

@RunWith(RobolectricTestRunner::class)
class PlayerSlotsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val slotA = mutableStateOf<SlotState>(selected("1"))
    private val slotB = mutableStateOf<SlotState>(selected("2"))
    private val events = mutableListOf<CompareEvent>()
    private val direction = mutableStateOf(LayoutDirection.Ltr)

    @Before
    fun setUp() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction.value) {
                BlStatsTheme {
                    PlayerSlots(
                        playerA = slotA.value,
                        playerB = slotB.value,
                        showProfileButtons = true,
                        onEvent = { events += it },
                        modifier = Modifier.testTag(RowTag),
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun selected(id: String): SlotState.Selected {
        val player = Player(
            id = id,
            name = "Name $id",
            avatarUrl = null,
            country = "UA",
            pp = 100.0,
            rank = 10,
            countryRank = 1,
            stats = null,
        )
        return SlotState.Selected(id, player)
    }

    private fun bounds(tag: String): Rect = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    // Без явной отправки уведомлений Compose не замечает запись, сделанную при остановленных часах.
    private fun change(block: () -> Unit) {
        composeRule.runOnIdle(block)
        Snapshot.sendApplyNotifications()
    }

    /** Обмен и два кадра: на первом пересобирается экран, на втором стартует анимация (прогресс 0). */
    private fun startSwap() {
        swap()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun swap() {
        change {
            val a = slotA.value
            slotA.value = slotB.value
            slotB.value = a
        }
    }

    /**
     * Идёт кадрами, пока измеренный прогресс обмена (угол иконки / 180, тот же, что задаёт орбиту карточек)
     * не достигнет [target], и возвращает измеренное значение: оно не зависит ни от длительности, ни от кривой.
     */
    private fun advanceToProgress(target: Float): Float {
        repeat(SwapAnimationMillis / FRAME_MILLIS + 1) {
            val progress = turns() / HALF_TURN_DEGREES
            if (progress >= target) return progress
            advance(FRAME_MILLIS)
        }
        val progress = turns() / HALF_TURN_DEGREES
        assertTrue("progress $progress did not reach $target", progress >= target)
        return progress
    }

    private fun advance(millis: Int) = composeRule.mainClock.advanceTimeBy(millis.toLong())

    private fun turns(): Float {
        val node = composeRule.onNodeWithTag(CompareSwapTag).fetchSemanticsNode()
        return node.config.getOrNull(SwapIconDegreesKey)!!.invoke()
    }

    @Test
    fun `a player without a rank gets a dash`() {
        val unranked = selected("1").let { it.copy(player = it.player?.copy(rank = 0)) }
        change { slotA.value = unranked }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText("#—", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("#10", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `player A passes over the swap button and player B under it`() {
        val button = bounds(CompareSwapTag)
        val radius = restRadius()
        startSwap()
        val progress = advanceToProgress(HALF_PHASE)
        assertTrue("progress $progress is not mid-swap", progress > 0f && progress < 1f)

        // После обмена карточка, едущая вправо, лежит в слоте B; sin(π·прогресс) > 0 на всём обмене.
        val goingRight = bounds(CompareSlotBTag)
        val goingLeft = bounds(CompareSlotATag)
        assertTrue(goingRight.center.y < button.center.y)
        assertTrue(goingLeft.center.y > button.center.y)
        // По x карточки стоят на орбите: центр кнопки ∓ dx·cos(π·измеренный прогресс).
        val shift = radius * cos(PI * progress).toFloat()
        assertEquals(button.center.x - shift, goingRight.center.x, ORBIT_TOLERANCE_PX)
        assertEquals(button.center.x + shift, goingLeft.center.x, ORBIT_TOLERANCE_PX)
    }

    @Test
    fun `radius of the orbit does not depend on the phase`() {
        val radius = restRadius()
        val buttonX = bounds(CompareSwapTag).center.x
        startSwap()
        repeat(SwapAnimationMillis / FRAME_MILLIS) {
            advance(FRAME_MILLIS)
            val progress = turns() / HALF_TURN_DEGREES
            // Карточка, едущая вправо (слот B): x = центр кнопки − dx·cos(π·прогресс).
            val expected = buttonX - radius * cos(PI * progress).toFloat()
            assertEquals(expected, bounds(CompareSlotBTag).center.x, ORBIT_TOLERANCE_PX)
        }
    }

    @Test
    fun `in RTL the card leaving the start side still passes over the button`() {
        change { direction.value = LayoutDirection.Rtl }
        composeRule.mainClock.advanceTimeByFrame()
        val button = bounds(CompareSwapTag)
        // В RTL слот A справа, B слева.
        assertTrue(bounds(CompareSlotATag).center.x > button.center.x)
        startSwap()
        advanceToProgress(HALF_PHASE)

        // Карточка, ушедшая со стороны начала строки, теперь в слоте B (слева) и идёт поверху.
        assertTrue(bounds(CompareSlotBTag).center.y < button.center.y)
        assertTrue(bounds(CompareSlotATag).center.y > button.center.y)
        advance(SwapAnimationMillis)
        assertTrue(bounds(CompareSlotATag).center.x > button.center.x)
    }

    @Test
    fun `tapping the button mid-animation hits the button, not a card`() {
        startSwap()
        advanceToProgress(HALF_PHASE)

        composeRule.onNodeWithTag(CompareSwapTag).performClick()

        assertEquals(listOf<CompareEvent>(CompareEvent.SwapPlayers), events)
    }

    /** Расстояние от центра слота до центра кнопки в покое. */
    private fun restRadius() = abs(bounds(CompareSwapTag).center.x - bounds(CompareSlotATag).center.x)

    @Test
    fun `cards shrink mid-swap and stay inside the slots row`() {
        val row = bounds(RowTag)
        val width = bounds(CompareSlotATag).width
        swap()
        composeRule.mainClock.advanceTimeByFrame()
        var shrunk = false
        repeat(SwapAnimationMillis / FRAME_MILLIS) {
            advance(FRAME_MILLIS)
            listOf(CompareSlotATag, CompareSlotBTag).forEach {
                val b = bounds(it)
                assertTrue("$it $b outside $row", b.top >= row.top - POSITION_TOLERANCE_PX)
                assertTrue("$it $b outside $row", b.bottom <= row.bottom + POSITION_TOLERANCE_PX)
                assertTrue("$it $b outside $row", b.left >= row.left - POSITION_TOLERANCE_PX)
                assertTrue("$it $b outside $row", b.right <= row.right + POSITION_TOLERANCE_PX)
                if (b.width < width - POSITION_TOLERANCE_PX) shrunk = true
            }
        }
        assertTrue(shrunk)
    }

    @Test
    fun `cards end exactly in their slots at full size`() {
        val a = bounds(CompareSlotATag)
        val b = bounds(CompareSlotBTag)
        swap()
        composeRule.mainClock.advanceTimeByFrame()
        advance(SwapAnimationMillis * HALF)

        assertBounds(a, bounds(CompareSlotATag))
        assertBounds(b, bounds(CompareSlotBTag))
    }

    @Test
    fun `first frame after swap shows the cards where they were`() {
        val a = bounds(CompareSlotATag)
        val b = bounds(CompareSlotBTag)
        swap()
        composeRule.mainClock.advanceTimeByFrame()

        // Игроки сменили слоты, но на экране каждый ещё стоит на прежнем месте.
        assertBounds(b, bounds(CompareSlotATag))
        assertBounds(a, bounds(CompareSlotBTag))
    }

    @Test
    fun `picking another player does not animate`() {
        val a = bounds(CompareSlotATag)
        change { slotA.value = selected("3") }
        composeRule.mainClock.advanceTimeByFrame()
        advance(SwapAnimationMillis / HALF)

        assertBounds(a, bounds(CompareSlotATag))
        assertEquals(0f, turns(), ANGLE_TOLERANCE_DEGREES)
    }

    @Test
    fun `first show does not animate`() {
        val a = bounds(CompareSlotATag)
        val b = bounds(CompareSlotBTag)
        advance(SwapAnimationMillis / HALF)

        assertBounds(a, bounds(CompareSlotATag))
        assertBounds(b, bounds(CompareSlotBTag))
    }

    @Test
    fun `swapping with an empty slot animates`() {
        change { slotB.value = SlotState.Empty }
        composeRule.mainClock.advanceTimeByFrame()
        advance(SwapAnimationMillis * HALF)
        assertEquals(0f, turns(), ANGLE_TOLERANCE_DEGREES)

        startSwap()
        advanceToProgress(HALF_PHASE)
        assertTrue(turns() > 0f)
        advance(SwapAnimationMillis * HALF)
        assertEquals(HALF_TURN_DEGREES, turns(), ANGLE_TOLERANCE_DEGREES)
    }

    @Test
    fun `emptying the second slot is not a swap and does not animate`() {
        change { slotA.value = SlotState.Empty }
        composeRule.mainClock.advanceTimeByFrame()
        advance(SwapAnimationMillis * HALF)
        // Теперь (Empty, P2); P2 уходит, остаются два пустых слота.
        change { slotB.value = SlotState.Empty }
        composeRule.mainClock.advanceTimeByFrame()
        val x = bounds(CompareSlotATag).center.x
        advance(SwapAnimationMillis / HALF)

        assertEquals(0f, turns(), ANGLE_TOLERANCE_DEGREES)
        assertEquals(x, bounds(CompareSlotATag).center.x, POSITION_TOLERANCE_PX)
    }

    @Test
    fun `swap again mid-animation does not make the cards jump`() {
        startSwap()
        advanceToProgress(HALF_PHASE)
        val before = bounds(CompareSlotBTag).center
        advance(FRAME_MILLIS)
        val after = bounds(CompareSlotBTag).center
        val normalStep = (after - before).getDistance()

        // Карточка из слота B уходит в слот A; сдвиг между кадрами не больше обычного шага анимации.
        swap()
        composeRule.mainClock.advanceTimeByFrame()
        val jump = (bounds(CompareSlotATag).center - after).getDistance()
        assertTrue("jump $jump, normal step $normalStep", jump <= normalStep + ORBIT_TOLERANCE_PX)
    }

    @Test
    fun `swap icon turns clockwise by half a turn per swap`() {
        assertEquals(0f, turns(), ANGLE_TOLERANCE_DEGREES)
        startSwap()
        val progress = advanceToProgress(HALF_PHASE)
        // Иконка идёт по часовой (угол растёт) и остаётся в пределах одного полуоборота.
        assertTrue("progress $progress", progress >= HALF_PHASE && progress < 1f)
        advance(FRAME_MILLIS)
        assertTrue(turns() / HALF_TURN_DEGREES > progress)
        advance(SwapAnimationMillis * HALF)
        assertEquals(HALF_TURN_DEGREES, turns(), ANGLE_TOLERANCE_DEGREES)

        swap()
        composeRule.mainClock.advanceTimeByFrame()
        advance(SwapAnimationMillis * HALF)
        assertEquals(HALF_TURN_DEGREES * HALF, turns(), ANGLE_TOLERANCE_DEGREES)
    }

    @Test
    fun `isSwap recognises only a mirrored and changed pair`() {
        assertTrue(isSwap("1" to "2", "2" to "1"))
        assertTrue(isSwap("1" to null, null to "1"))
        assertFalse(isSwap(null to null, null to null))
        assertFalse(isSwap("1" to "1", "1" to "1"))
        assertFalse(isSwap("1" to "2", "3" to "2"))
        assertFalse(isSwap("1" to null, null to null))
        assertFalse(isSwap(null to "1", null to null))
    }

    private fun assertBounds(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, POSITION_TOLERANCE_PX)
        assertEquals(expected.top, actual.top, POSITION_TOLERANCE_PX)
        assertEquals(expected.right, actual.right, POSITION_TOLERANCE_PX)
        assertEquals(expected.bottom, actual.bottom, POSITION_TOLERANCE_PX)
    }
}

private const val FRAME_MILLIS = 16
