package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WidgetActualSizeTest {
    // A 4x1 widget on a phone: about 250x60 dp in portrait and 400x50 dp in landscape.
    private val fourByOne = WidgetBounds(minWidthDp = 250, maxWidthDp = 400, minHeightDp = 50, maxHeightDp = 60)

    @Test
    fun `in portrait the real size is the minimum width and the maximum height`() {
        val size = actualWidgetSize(fourByOne, landscape = false, declared = COMPACT_SIZE)

        assertEquals(DpSize(250.dp, 60.dp), size)
    }

    @Test
    fun `in landscape the real size is the maximum width and the minimum height`() {
        val size = actualWidgetSize(fourByOne, landscape = true, declared = COMPACT_SIZE)

        assertEquals(DpSize(400.dp, 50.dp), size)
    }

    @Test
    fun `without options the declared size of the chosen layout is used`() {
        val empty = WidgetBounds(0, 0, 0, 0)

        assertEquals(MEDIUM_SIZE, actualWidgetSize(empty, landscape = false, declared = MEDIUM_SIZE))
        assertEquals(MEDIUM_SIZE, actualWidgetSize(empty, landscape = true, declared = MEDIUM_SIZE))
    }

    @Test
    fun `a missing dimension also falls back to the declared size`() {
        val noHeight = fourByOne.copy(maxHeightDp = 0)

        assertEquals(LARGE_SIZE, actualWidgetSize(noHeight, landscape = false, declared = LARGE_SIZE))
    }
}
