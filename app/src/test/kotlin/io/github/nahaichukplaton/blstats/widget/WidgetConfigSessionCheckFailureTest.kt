package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.background.FakeWidgetController
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/** Отдельный класс на Robolectric: сбой проверки пишется в `Log`, а в обычном юнит-тесте он не подменён. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WidgetConfigSessionCheckFailureTest {
    private val store = testConfigStore()
    private val checks = FakeCheckRequester()

    private fun TestScope.session() = WidgetConfigSession(
        scope = backgroundScope,
        widgetId = WIDGET_ID,
        kind = WidgetKind.Profile,
        store = store,
        sizes = FakeWidgetSizeSource(),
        pinner = FakePinner(),
        widget = FakeWidgetController(present = true),
        checks = checks,
        default = ::WidgetConfig,
        sanitize = WidgetConfig::sanitized,
        needsCheck = { _, _ -> true },
    )

    @Test
    fun `a failed check request does not keep the screen open and the saved config stays`() = runTest {
        checks.failure = IOException("work database is unavailable")
        val session = session()
        val effects = mutableListOf<WidgetConfigEffect>()
        backgroundScope.launch { session.effect.collect { effects += it } }
        runCurrent()

        session.change(WidgetConfig(playerId = "7"))
        session.done()
        runCurrent()

        assertEquals("7", store.get(WIDGET_ID)?.playerId)
        assertEquals(listOf<WidgetConfigEffect>(WidgetConfigEffect.Finish(saved = true)), effects)
    }

    private companion object {
        const val WIDGET_ID = 7
    }
}
