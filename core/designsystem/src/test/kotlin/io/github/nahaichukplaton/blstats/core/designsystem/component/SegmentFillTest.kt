package io.github.nahaichukplaton.blstats.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentFillTest {
    @Test
    fun `fill span grows from the start edge when anchored at start`() {
        assertEquals(SegmentFillSpan(0f, 0f), segmentFillSpan(0f, anchorAtStart = true))
        assertEquals(SegmentFillSpan(0f, 0.5f), segmentFillSpan(0.5f, anchorAtStart = true))
        assertEquals(SegmentFillSpan(0f, 1f), segmentFillSpan(1f, anchorAtStart = true))
    }

    @Test
    fun `fill span grows from the end edge when anchored at end`() {
        assertEquals(SegmentFillSpan(1f, 1f), segmentFillSpan(0f, anchorAtStart = false))
        assertEquals(SegmentFillSpan(0.5f, 1f), segmentFillSpan(0.5f, anchorAtStart = false))
        assertEquals(SegmentFillSpan(0f, 1f), segmentFillSpan(1f, anchorAtStart = false))
    }

    @Test
    fun `fill span clamps out of range fractions`() {
        assertEquals(SegmentFillSpan(0f, 1f), segmentFillSpan(1.2f, anchorAtStart = true))
        assertEquals(SegmentFillSpan(1f, 1f), segmentFillSpan(-0.1f, anchorAtStart = false))
    }

    @Test
    fun `two segments flow in both directions`() {
        // All maps (0) -> Common only (1): the new segment fills from its start, the old one collapses to its end.
        assertTrue(segmentFillAnchorAfter(current = false, index = 1, previousSelected = 0, newSelected = 1))
        assertFalse(segmentFillAnchorAfter(current = true, index = 0, previousSelected = 0, newSelected = 1))
        // And back: the new segment fills from its end, the old one collapses to its start.
        assertFalse(segmentFillAnchorAfter(current = true, index = 0, previousSelected = 1, newSelected = 0))
        assertTrue(segmentFillAnchorAfter(current = false, index = 1, previousSelected = 1, newSelected = 0))
    }

    @Test
    fun `three segments anchor towards the other participant`() {
        assertFalse(segmentFillAnchorAfter(current = true, index = 0, previousSelected = 0, newSelected = 2))
        assertTrue(segmentFillAnchorAfter(current = false, index = 2, previousSelected = 0, newSelected = 2))
        assertTrue(segmentFillAnchorAfter(current = false, index = 2, previousSelected = 1, newSelected = 2))
        assertFalse(segmentFillAnchorAfter(current = true, index = 1, previousSelected = 1, newSelected = 2))
    }

    @Test
    fun `segment outside the pair keeps its anchor`() {
        assertTrue(segmentFillAnchorAfter(current = true, index = 1, previousSelected = 0, newSelected = 2))
        assertFalse(segmentFillAnchorAfter(current = false, index = 1, previousSelected = 2, newSelected = 0))
    }

    @Test
    fun `quick chain 0 to 1 to 2 keeps anchors until the segment itself changes`() {
        val anchors = replay(count = 3, selections = listOf(0, 1, 2))
        // Segment 0 collapsed towards segment 1 and was not touched by 1 -> 2.
        assertFalse(anchors[0].last())
        // Segment 1 filled from its start (0 -> 1), then collapses towards segment 2 (1 -> 2).
        assertEquals(listOf(false, true, false), anchors[1])
        assertEquals(listOf(false, false, true), anchors[2])
    }

    @Test
    fun `quick chain 2 to 1 to 0 does not flip the segment that already collapsed`() {
        val anchors = replay(count = 3, selections = listOf(2, 1, 0))
        // Segment 2 collapsed towards segment 1 (anchor at start) and must keep it when 1 -> 0 happens.
        assertEquals(listOf(false, true, true), anchors[2])
        assertEquals(listOf(false, false, false), anchors[0])
    }

    @Test
    fun `anchor holder starts without animation and tracks selection changes`() {
        val holder = SegmentFillAnchor(initialSelected = 1)
        holder.update(index = 2, selectedIndex = 1)
        assertFalse(holder.atStart)
        holder.update(index = 2, selectedIndex = 2)
        assertTrue(holder.atStart)
        holder.update(index = 2, selectedIndex = 2)
        assertTrue(holder.atStart)
    }

    @Test
    fun `selection outside options does not crash`() {
        val holder = SegmentFillAnchor(initialSelected = -1)
        holder.update(index = 0, selectedIndex = -1)
        holder.update(index = 0, selectedIndex = 0)
        holder.update(index = 0, selectedIndex = -1)
        assertTrue(holder.atStart)
    }

    /** Для каждого сегмента: его якорь после каждого выбора из [selections] (первый выбор начальный). */
    private fun replay(count: Int, selections: List<Int>): List<List<Boolean>> {
        val holders = List(count) { SegmentFillAnchor(selections.first()) }
        val history = List(count) { mutableListOf(false) }
        selections.drop(1).forEach { selected ->
            holders.forEachIndexed { index, holder ->
                holder.update(index, selected)
                history[index] += holder.atStart
            }
        }
        return history
    }
}
