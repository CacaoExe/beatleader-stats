package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CompareWidgetFormatTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val ahead = CompareWidgetState.Ready(
        a = ComparePlayer("1", "Alice", "9,120.50", "#8,450"),
        b = ComparePlayer("2", "Bob", "8,600.00", "#9,880"),
        ppDifference = WidgetChange("+520.50", WidgetTrend.Up, "520.50"),
        leader = CompareSide.A,
        wins = null,
        opponentId = "2",
        meId = "1",
    )
    private val behind = ahead.copy(ppDifference = WidgetChange("\u2212520.50", WidgetTrend.Down, "520.50"))
    private val tied = ahead.copy(ppDifference = WidgetChange("0.00", WidgetTrend.Flat, "0.00"), leader = null)

    private fun layout(w: Int, h: Int, ready: CompareWidgetState.Ready = ahead) =
        compareLayout(CompareWidgetConfig(), ready, DpSize(w.dp, h.dp))

    @Test
    fun `the phrase says who is ahead with an arrow and an unsigned number`() {
        val regular = layout(270, 180)

        assertEquals("\u25B2 520.50 pp ahead", compareDiffText(context, ahead, regular))
        assertEquals("\u25BC 520.50 pp behind", compareDiffText(context, behind, regular))
        assertEquals("Tied", compareDiffText(context, tied, regular))
    }

    @Test
    fun `the spoken phrase has no arrow`() {
        assertEquals("520.50 pp ahead", compareDiffDescription(context, ahead))
        assertEquals("520.50 pp behind", compareDiffDescription(context, behind))
        assertEquals("Tied", compareDiffDescription(context, tied))
    }

    @Test
    fun `a tiny widget and a strip keep the signed number`() {
        assertEquals("+520.50 pp", compareDiffText(context, ahead, layout(270, 90)))
        assertEquals("\u2212520.50 pp", compareDiffText(context, behind, layout(270, 90)))
        assertEquals("+520", compareDiffText(context, ahead, layout(58, 78).copy(diffDecimals = false)))
    }
}
