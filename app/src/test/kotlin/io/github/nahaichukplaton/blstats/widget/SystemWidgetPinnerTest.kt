package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SystemWidgetPinnerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val pinner = SystemWidgetPinner(context)

    @Test
    fun `each kind opens its own config screen`() {
        val shadow = shadowOf(context as android.app.Application)

        pinner.startConfiguration(WidgetKind.Profile)
        assertEquals(WidgetConfigActivity::class.java.name, shadow.nextStartedActivity.component?.className)
        pinner.startConfiguration(WidgetKind.Compare)
        assertEquals(CompareWidgetConfigActivity::class.java.name, shadow.nextStartedActivity.component?.className)
    }

    @Test
    fun `each kind pins its own receiver and gets its own callback`() {
        assertEquals(BlStatsWidgetReceiver::class.java, WidgetKind.Profile.widgetReceiver())
        assertEquals(CompareWidgetReceiver::class.java, WidgetKind.Compare.widgetReceiver())
        assertEquals(WidgetPinnedReceiver::class.java, WidgetKind.Profile.callbackReceiver())
        assertEquals(ComparePinnedReceiver::class.java, WidgetKind.Compare.callbackReceiver())
    }
}
