package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.background.FakeWidgetController
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetConfigSessionTest {
    private val store = testConfigStore()
    private val widget = FakeWidgetController(present = true)
    private val checks = FakeCheckRequester()
    private val pinner = FakePinner()
    private val sizes = FakeWidgetSizeSource()

    private fun TestScope.session(
        widgetId: Int = WIDGET_ID,
        scope: CoroutineScope = backgroundScope,
        needsCheck: (WidgetConfig, WidgetConfig?) -> Boolean = { _, _ -> false },
    ) = WidgetConfigSession(
        scope = scope,
        widgetId = widgetId,
        kind = WidgetKind.Profile,
        store = store,
        sizes = sizes,
        pinner = pinner,
        widget = widget,
        checks = checks,
        default = ::WidgetConfig,
        sanitize = WidgetConfig::sanitized,
        needsCheck = needsCheck,
    )

    private fun TestScope.collectEffects(session: WidgetConfigSession<WidgetConfig>): List<WidgetConfigEffect> {
        val effects = mutableListOf<WidgetConfigEffect>()
        backgroundScope.launch { session.effect.collect { effects += it } }
        return effects
    }

    @Test
    fun `existing widget seeds from saved config`() = runTest {
        store.save(WIDGET_ID, WidgetConfig(playerId = "42"))
        store.savePending(WidgetConfig(playerId = "pending"))

        val session = session()
        assertNull(session.config.value)
        runCurrent()

        assertEquals("42", session.config.value?.playerId)
    }

    @Test
    fun `placed widget without saved config seeds from pending`() = runTest {
        store.savePending(WidgetConfig(playerId = "pending"))

        val session = session()
        runCurrent()

        assertEquals("pending", session.config.value?.playerId)
    }

    @Test
    fun `new widget ignores pending and starts from default`() = runTest {
        store.savePending(WidgetConfig(playerId = "pending"))

        val session = session(widgetId = NEW_WIDGET)
        runCurrent()

        assertTrue(session.isNew)
        assertEquals(WidgetConfig(), session.config.value)
    }

    @Test
    fun `second done while saving saves once for a placed widget`() = runTest {
        val session = session()
        val effects = collectEffects(session)
        runCurrent()

        session.done()
        session.done()
        runCurrent()

        assertEquals(1, widget.updates)
        assertEquals(listOf<WidgetConfigEffect>(WidgetConfigEffect.Finish(saved = true)), effects)
    }

    @Test
    fun `second done while saving saves once for a new widget`() = runTest {
        val session = session(widgetId = NEW_WIDGET)
        val effects = collectEffects(session)
        runCurrent()

        session.done()
        session.done()
        runCurrent()

        assertEquals(1, pinner.requests)
        assertEquals(listOf(WidgetKind.Profile), pinner.kinds)
        assertEquals(WidgetConfig(), store.pending())
        assertEquals(listOf<WidgetConfigEffect>(WidgetConfigEffect.Finish(saved = true)), effects)
    }

    @Test
    fun `done saves the changed config for a placed widget`() = runTest {
        val session = session()
        runCurrent()

        session.change(WidgetConfig(playerId = "7"))
        session.done()
        runCurrent()

        assertEquals("7", store.get(WIDGET_ID)?.playerId)
    }

    @Test
    fun `refused pin clears pending`() = runTest {
        pinner.accepts = false
        val session = session(widgetId = NEW_WIDGET)
        val effects = collectEffects(session)
        runCurrent()

        session.done()
        runCurrent()

        assertNull(store.pending())
        assertEquals(listOf<WidgetConfigEffect>(WidgetConfigEffect.Finish(saved = true)), effects)
    }

    @Test
    fun `check is requested only when needsCheck says so`() = runTest {
        val needsCheck: (WidgetConfig, WidgetConfig?) -> Boolean = { _, initial -> initial == null }

        val first = session(needsCheck = needsCheck)
        runCurrent()
        first.done()
        runCurrent()
        assertEquals(1, checks.requests)

        // Теперь настройка у виджета уже есть.
        val second = session(needsCheck = needsCheck)
        runCurrent()
        second.done()
        runCurrent()
        assertEquals(1, checks.requests)
    }

    @Test
    fun `cancel finishes without saving`() = runTest {
        val session = session()
        val effects = collectEffects(session)
        runCurrent()

        session.cancel()
        runCurrent()

        assertEquals(listOf<WidgetConfigEffect>(WidgetConfigEffect.Finish(saved = false)), effects)
        assertNull(store.get(WIDGET_ID))
    }

    @Test
    fun `current size is offered only for a placed widget with known bounds`() = runTest {
        sizes.bounds = WidgetBounds(minWidthDp = 180, maxWidthDp = 200, minHeightDp = 90, maxHeightDp = 100)

        val placed = session().frame.value
        assertEquals(WidgetPreviewChoice.Current, placed.previewChoices.first())
        assertEquals(WidgetPreviewChoice.Current, placed.previewChoice)
        assertEquals(DpSize(180.dp, 100.dp), placed.previewSize)
        assertFalse(placed.isNewWidget)

        val new = session(widgetId = NEW_WIDGET).frame.value
        assertEquals(WidgetPreviewChoice.presets, new.previewChoices)
        assertEquals(WidgetPreviewChoice.Preset(WidgetPreviewSize.Medium), new.previewChoice)
        assertTrue(new.isNewWidget)

        sizes.bounds = WidgetBounds(0, 0, 0, 0)
        val unknown = session().frame.value
        assertEquals(WidgetPreviewChoice.presets, unknown.previewChoices)
    }

    @Test
    fun `selecting a preview choice changes the preview size only`() = runTest {
        val session = session(widgetId = NEW_WIDGET)
        runCurrent()
        val before = session.config.value

        session.selectPreview(WidgetPreviewChoice.Preset(WidgetPreviewSize.Wide))

        assertEquals(WidgetPreviewSize.Wide.size, session.frame.value.previewSize)
        assertEquals(WidgetPreviewChoice.Preset(WidgetPreviewSize.Wide), session.frame.value.previewChoice)
        assertEquals(before, session.config.value)
    }

    private companion object {
        const val WIDGET_ID = 7
        const val NEW_WIDGET = 0
    }
}
