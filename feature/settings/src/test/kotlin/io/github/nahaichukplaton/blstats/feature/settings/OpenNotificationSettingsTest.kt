package io.github.nahaichukplaton.blstats.feature.settings

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class OpenNotificationSettingsTest {
    @Test
    fun `opens the app notification settings for this package`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        context.openNotificationSettings()

        val intent = shadowOf(context as android.app.Application).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(context.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }
}
