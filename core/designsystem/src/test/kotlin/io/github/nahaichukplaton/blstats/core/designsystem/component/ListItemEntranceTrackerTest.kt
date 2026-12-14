package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListItemEntranceTrackerTest {
    private fun ListItemEntranceTracker.show(key: String): Boolean = shouldAnimate(key).also { markShown(key) }

    private fun ListItemEntranceTracker.join(frame: Long, vararg indices: Int) =
        indices.forEach { joinBatch(frame, it) }

    @Test
    fun `a new key animates, a shown key on another position does not`() {
        val tracker = ListItemEntranceTracker()

        assertTrue(tracker.show("a"))
        assertFalse(tracker.show("a"))
    }

    @Test
    fun `should animate has no side effects until the show is marked`() {
        val tracker = ListItemEntranceTracker()

        assertTrue(tracker.shouldAnimate("a"))
        assertTrue(tracker.shouldAnimate("a"))
        tracker.markShown("a")
        assertFalse(tracker.shouldAnimate("a"))
    }

    @Test
    fun `a key that left the list animates again, the ones that stayed do not`() {
        val tracker = ListItemEntranceTracker()
        tracker.show("a")
        tracker.show("b")

        tracker.retain(listOf("b"))

        assertTrue(tracker.show("a"))
        assertFalse(tracker.show("b"))
    }

    @Test
    fun `mark all shown skips the animation`() {
        val tracker = ListItemEntranceTracker()

        tracker.markAllShown(listOf("a", "b"))

        assertFalse(tracker.show("a"))
        assertFalse(tracker.show("b"))
        assertTrue(tracker.show("c"))
    }

    @Test
    fun `another scope forgets everything, the same scope keeps it`() {
        val tracker = ListItemEntranceTracker()
        tracker.reset("1")
        tracker.show("a")

        tracker.reset("1")
        assertFalse(tracker.show("a"))

        tracker.reset("2")
        assertTrue(tracker.show("a"))
    }

    @Test
    fun `saved state restores shown keys and the scope`() {
        val tracker = ListItemEntranceTracker()
        tracker.reset("1")
        tracker.show("a")
        tracker.show("b")

        val restored = ListItemEntranceTracker.fromSaved(tracker.toSaved())

        assertEquals("1", restored.scopeKey)
        assertFalse(restored.show("a"))
        assertFalse(restored.show("b"))
        assertTrue(restored.show("c"))
    }

    @Test
    fun `saver round trip keeps the state`() {
        val tracker = ListItemEntranceTracker()
        tracker.reset("1")
        tracker.show("a")
        val saver = ListItemEntranceTracker.Saver

        val saved = with(saver) { SaverScope { true }.save(tracker) }!!
        val restored = saver.restore(saved)!!

        assertEquals("1", restored.scopeKey)
        assertFalse(restored.show("a"))
    }

    @Test
    fun `batch position counts the rows above in the same frame regardless of join order`() {
        val tracker = ListItemEntranceTracker()
        tracker.join(100L, 3, 1, 2)

        assertEquals(listOf(0, 1, 2), listOf(1, 2, 3).map { tracker.batchPosition(100L, it) })
    }

    @Test
    fun `batch position is capped`() {
        val tracker = ListItemEntranceTracker()
        val last = ListItemEntranceMaxBatchPosition + 3
        tracker.join(100L, *(0..last).toList().toIntArray())

        assertEquals(ListItemEntranceMaxBatchPosition, tracker.batchPosition(100L, last))
    }

    @Test
    fun `a new frame starts its own batch and only two batches are kept`() {
        val tracker = ListItemEntranceTracker()
        tracker.join(100L, 0, 1)
        tracker.join(200L, 0, 1)
        tracker.join(300L, 0, 1)

        assertEquals(0, tracker.batchPosition(100L, 1))
        assertEquals(1, tracker.batchPosition(200L, 1))
        assertEquals(1, tracker.batchPosition(300L, 1))
    }

    @Test
    fun `a cancelled row does not shift its neighbours`() {
        val tracker = ListItemEntranceTracker()
        tracker.join(100L, 0, 1, 2)

        tracker.leaveBatch(100L, 1)

        assertEquals(1, tracker.batchPosition(100L, 2))
    }
}
