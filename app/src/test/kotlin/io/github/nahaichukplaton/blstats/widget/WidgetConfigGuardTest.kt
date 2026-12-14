package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WidgetConfigGuardTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val profile = ComponentName(context, BlStatsWidgetReceiver::class.java)
    private val compare = ComponentName(context, CompareWidgetReceiver::class.java)

    @Test
    fun `a widget of the matching receiver is accepted`() {
        assertTrue(acceptsWidget(7, profile, profile))
        assertTrue(acceptsWidget(7, compare, compare))
    }

    @Test
    fun `a widget of the other kind or an unknown one is rejected`() {
        assertFalse(acceptsWidget(7, compare, profile))
        assertFalse(acceptsWidget(7, profile, compare))
        assertFalse(acceptsWidget(7, null, profile))
    }

    @Test
    fun `a new widget from the app has no id and is accepted`() {
        assertTrue(acceptsWidget(AppWidgetManager.INVALID_APPWIDGET_ID, null, profile))
    }

    @Test
    fun `the system lookup uses the provider of the placed widget`() {
        val info = AppWidgetProviderInfo().apply { provider = compare }
        shadowOf(AppWidgetManager.getInstance(context)).addBoundWidget(7, info)

        assertTrue(context.acceptsWidget(7, CompareWidgetReceiver::class.java))
        assertFalse(context.acceptsWidget(7, BlStatsWidgetReceiver::class.java))
        assertFalse(context.acceptsWidget(8, CompareWidgetReceiver::class.java))
    }
}
