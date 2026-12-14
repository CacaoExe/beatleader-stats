package io.github.nahaichukplaton.blstats.feature.settings

import android.content.Context
import android.util.AndroidRuntimeException
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MediaCacheStoreTest {
    private fun TestScope.store(clearWebView: () -> Unit): AndroidMediaCacheStore {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return AndroidMediaCacheStore(
            context = ApplicationProvider.getApplicationContext<Context>(),
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
            clearWebView = clearWebView,
        )
    }

    @Test
    fun `a WebView that cannot be created does not fail the clearing`() = runTest {
        var attempts = 0
        val store = store {
            attempts++
            throw AndroidRuntimeException("no WebView")
        }

        store.clear()

        assertEquals(1, attempts)
    }
}
