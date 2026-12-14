package io.github.nahaichukplaton.blstats.feature.compare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapEntranceTrackerTest {
    /** Решение и сразу отметка, как делает композиция строки. */
    private fun MapEntranceTracker.onShown(key: String, index: Int): Boolean =
        shouldAnimate(key, index).also { markShown(key, index) }

    @Test
    fun `a map animates on the first show and on a new index, not on a repeat`() {
        val tracker = MapEntranceTracker()

        assertTrue(tracker.onShown("a", 2))
        assertFalse(tracker.onShown("a", 2))
        assertTrue(tracker.onShown("a", 5))
        assertFalse(tracker.onShown("a", 5))
        assertTrue(tracker.onShown("a", 2))
    }

    private fun MapEntranceTracker.join(frame: Long, vararg indices: Int) = indices.forEach { joinBatch(frame, it) }

    @Test
    fun `batch position counts the cards above in the same frame regardless of join order`() {
        val tracker = MapEntranceTracker()
        tracker.join(100L, 3, 1, 2)

        assertEquals(listOf(0, 1, 2), listOf(1, 2, 3).map { tracker.batchPosition(100L, it) })
    }

    @Test
    fun `batch position is capped`() {
        val tracker = MapEntranceTracker()
        tracker.join(100L, *(0..MapEntranceMaxBatchPosition + 3).toList().toIntArray())

        assertEquals(MapEntranceMaxBatchPosition, tracker.batchPosition(100L, MapEntranceMaxBatchPosition + 3))
    }

    @Test
    fun `a new frame starts the batch from zero`() {
        val tracker = MapEntranceTracker()
        tracker.join(100L, 0, 1)

        tracker.join(200L, 5, 6)

        assertEquals(0, tracker.batchPosition(200L, 5))
        assertEquals(1, tracker.batchPosition(200L, 6))
    }

    @Test
    fun `saved state restores shown maps and the pair`() {
        val tracker = MapEntranceTracker()
        tracker.usePair("1|2")
        tracker.onShown("a", 0)
        tracker.onShown("b", 1)

        val restored = MapEntranceTracker.fromSaved(tracker.toSaved())

        assertEquals("1|2", restored.pairKey)
        assertFalse(restored.onShown("a", 0))
        assertFalse(restored.onShown("b", 1))
        assertTrue(restored.onShown("c", 2))
    }

    @Test
    fun `another pair forgets everything, the same pair keeps it`() {
        val tracker = MapEntranceTracker()
        tracker.usePair("1|2")
        tracker.onShown("a", 0)

        tracker.usePair("1|2")
        assertFalse(tracker.onShown("a", 0))

        tracker.usePair("1|3")
        assertTrue(tracker.onShown("a", 0))
    }

    @Test
    fun `a new frame does not collapse the position of the previous batch`() {
        val tracker = MapEntranceTracker()
        tracker.join(100L, 0, 1, 2)

        tracker.join(200L, 7)

        assertEquals(2, tracker.batchPosition(100L, 2))
        assertEquals(0, tracker.batchPosition(200L, 7))
    }

    @Test
    fun `only the last two batches are kept`() {
        val tracker = MapEntranceTracker()
        tracker.join(100L, 0, 1)
        tracker.join(200L, 0, 1)
        tracker.join(300L, 0, 1)

        assertEquals(0, tracker.batchPosition(100L, 1))
        assertEquals(1, tracker.batchPosition(200L, 1))
        assertEquals(1, tracker.batchPosition(300L, 1))
    }

    @Test
    fun `a cancelled card does not shift its neighbours`() {
        val tracker = MapEntranceTracker()
        tracker.join(100L, 0, 1, 2)

        tracker.leaveBatch(100L, 1)

        assertEquals(1, tracker.batchPosition(100L, 2))
    }

    @Test
    fun `should animate has no side effects until the show is marked`() {
        val tracker = MapEntranceTracker()

        assertTrue(tracker.shouldAnimate("a", 0))
        assertTrue(tracker.shouldAnimate("a", 0))
        tracker.markShown("a", 0)
        assertFalse(tracker.shouldAnimate("a", 0))
    }

    @Test
    fun `a map that left the list and came back to the same index animates again`() {
        val tracker = MapEntranceTracker()
        tracker.onShown("a", 1)
        tracker.onShown("b", 0)

        tracker.retain(listOf("b"))

        assertTrue(tracker.onShown("a", 1))
    }

    @Test
    fun `a map that stayed in the list on the same index does not animate after retain`() {
        val tracker = MapEntranceTracker()
        tracker.onShown("a", 1)
        tracker.onShown("b", 0)

        tracker.retain(listOf("b", "a"))
        tracker.retain(listOf("b"))
        tracker.retain(listOf("b", "x"))

        assertFalse(tracker.onShown("b", 0))
    }

    @Test
    fun `saved state keeps only the maps retained`() {
        val tracker = MapEntranceTracker()
        tracker.onShown("a", 1)
        tracker.onShown("b", 0)
        tracker.retain(listOf("b"))

        val restored = MapEntranceTracker.fromSaved(tracker.toSaved())

        assertFalse(restored.onShown("b", 0))
        assertTrue(restored.onShown("a", 1))
    }

    @Test
    fun `pair key does not depend on the order of players`() {
        assertEquals(mapEntrancePairKey("1", "2"), mapEntrancePairKey("2", "1"))
        assertTrue(mapEntrancePairKey("1", "2") != mapEntrancePairKey("1", "3"))
    }
}
