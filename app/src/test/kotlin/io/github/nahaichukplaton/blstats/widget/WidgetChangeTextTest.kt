package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WidgetChangeTextTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the rank arrow follows the trend`() {
        assertEquals("▲12", changePartText(context, WidgetChangePart.Rank("12", WidgetTrend.Up)))
        assertEquals("▼12", changePartText(context, WidgetChangePart.Rank("12", WidgetTrend.Down)))
        assertEquals("±0", changePartText(context, WidgetChangePart.Rank("0", WidgetTrend.Flat)))
    }

    @Test
    fun `pp and the label come from the string resources`() {
        val pp = WidgetChangePart.Pp(WidgetChange("+24.32", WidgetTrend.Up, "24.32"))

        assertEquals("+24.32 pp", changePartText(context, pp))
        assertEquals("this week", changePartText(context, WidgetChangePart.ThisWeek))
    }

    @Test
    fun `only the rank has a spoken description`() {
        assertEquals("Rank up 12", changePartDescription(context, WidgetChangePart.Rank("12", WidgetTrend.Up)))
        assertEquals("Rank down 12", changePartDescription(context, WidgetChangePart.Rank("12", WidgetTrend.Down)))
        assertEquals("Rank unchanged", changePartDescription(context, WidgetChangePart.Rank("0", WidgetTrend.Flat)))
        assertNull(changePartDescription(context, WidgetChangePart.ThisWeek))
        assertNull(changePartDescription(context, WidgetChangePart.Pp(WidgetChange("+1", WidgetTrend.Up, "1"))))
    }
}
