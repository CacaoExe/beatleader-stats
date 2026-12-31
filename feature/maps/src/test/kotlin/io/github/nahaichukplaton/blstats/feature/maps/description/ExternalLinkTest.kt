package io.github.nahaichukplaton.blstats.feature.maps.description

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ExternalLinkTest {
    private class RecordingContext(private val failure: RuntimeException? = null) :
        ContextWrapper(RuntimeEnvironment.getApplication()) {
        val started = mutableListOf<Intent>()

        override fun startActivity(intent: Intent) {
            failure?.let { throw it }
            started += intent
        }
    }

    @Test
    fun `a link opens with a view intent`() {
        val context = RecordingContext()

        assertTrue(context.openExternalLink("https://discord.gg/abc"))

        val intent = context.started.single()
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://discord.gg/abc", intent.dataString)
        assertEquals(setOf(Intent.CATEGORY_BROWSABLE), intent.categories)
    }

    @Test
    fun `a device without a browser does not crash the app`() {
        assertFalse(RecordingContext(ActivityNotFoundException()).openExternalLink("https://discord.gg/abc"))
        assertFalse(RecordingContext(SecurityException()).openExternalLink("https://discord.gg/abc"))
    }
}
