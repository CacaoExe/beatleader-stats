package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.background.FakeWidgetController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowToast
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class WidgetPinnedReceiverTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = testConfigStore()
    private val widget = FakeWidgetController(present = true)
    private val checks = FakeCheckRequester()
    private val pending = WidgetConfig(playerId = "42", showAvatar = false)

    private fun receiver() = object : WidgetPinnedReceiver() {
        override fun dependencies(context: Context): Pair<PinnedWidgetHandler, CoroutineDispatcher> =
            PinnedWidgetHandler(store, widget, checks) to Dispatchers.Unconfined
    }

    private fun pinned(widgetId: Int) = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    @Test
    fun `the success callback shows a confirmation`() {
        receiver().onReceive(context, pinned(12))

        assertEquals("Widget added", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a callback without a widget id shows no confirmation`() {
        receiver().onReceive(context, Intent())

        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun `a callback with the invalid widget id shows no confirmation`() {
        receiver().onReceive(context, pinned(AppWidgetManager.INVALID_APPWIDGET_ID))

        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun `the new widget takes the pending config, is redrawn and asks for a check`() = runBlocking {
        store.savePending(pending)

        receiver().onReceive(context, pinned(12))

        assertEquals(pending, store.get(12))
        assertEquals(1, widget.updates)
        assertEquals(1, checks.requests)
        assertFalse(store.adoptPending(13))
    }

    @Test
    fun `when the first render already took the pending config the receiver does nothing`() = runBlocking {
        store.savePending(pending)
        assertEquals(Resolved(pending, adoptedPending = true), store.configFor(12))

        receiver().onReceive(context, pinned(12))

        assertEquals(pending, store.get(12))
        assertEquals(0, widget.updates)
        assertEquals(0, checks.requests)
    }

    @Test
    fun `a callback without a pending config leaves the widget alone`() = runBlocking {
        receiver().onReceive(context, pinned(12))

        assertNull(store.get(12))
        assertEquals(0, checks.requests)
    }

    @Test
    fun `a storage failure while taking the pending config does not escape the receiver`() {
        val uncaught = mutableListOf<Throwable>()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        try {
            val failing = object : WidgetPinnedReceiver() {
                override fun dependencies(context: Context): Pair<PinnedWidgetHandler, CoroutineDispatcher> =
                    PinnedWidgetHandler({ throw IOException("no space left on device") }, widget, checks) to
                        Dispatchers.Unconfined
            }

            failing.onReceive(context, pinned(12))

            assertTrue("escaped: $uncaught", uncaught.isEmpty())
            assertEquals(0, widget.updates)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }

    @Test
    fun `the pinner reports a refused request`() {
        val pinner = SystemWidgetPinner(context)

        // Robolectric's launcher does not support pinning, so the request is not accepted.
        assertEquals(false, pinner.requestPin())
        assertEquals(true, pinner.pinRefused.value)
    }
}
