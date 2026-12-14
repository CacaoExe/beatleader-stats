package io.github.nahaichukplaton.blstats.feature.settings

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class OpenBatterySettingsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    /** Контекст, у которого нет экрана оптимизации батареи: так ведут себя некоторые оболочки. */
    private class NoBatteryScreen(base: Context) : ContextWrapper(base) {
        override fun startActivity(intent: Intent) {
            if (intent.action == Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) {
                throw ActivityNotFoundException()
            }
            super.startActivity(intent)
        }
    }

    @Test
    fun `opens the battery optimization list`() {
        app.openBatterySettings()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, intent.action)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `falls back to the app details when the system has no battery screen`() {
        NoBatteryScreen(app).openBatterySettings()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:${app.packageName}", intent.data.toString())
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
