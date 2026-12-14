package io.github.nahaichukplaton.blstats.widget

import android.app.Application
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * Превью настройки рисует настоящий Glance-виджет: вывод `GlanceRemoteViews` раскладывается в `View` и измеряется,
 * прежний кадр остаётся, пока собирается новый, нажатия по превью ничего не запускают. NATIVE: иначе Robolectric меряет
 * текст фиктивно (см. `testing.md`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h900dp")
class GlancePreviewTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val probe = PreviewProbe()
    private val size = DpSize(180.dp, 110.dp)
    private val opponent = WidgetState.Profile(
        name = "Opponent",
        pp = "9,083.81",
        rank = "#8,725",
        ppChange = WidgetChange("+74.85", WidgetTrend.Up, "74.85"),
        rankChange = WidgetChange("+1,234", WidgetTrend.Up, "1,234"),
        country = "UA #12,210",
        skills = SkillValues(acc = 6100.0, tech = 820.0, pass = 2200.0),
        lastScore = null,
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val alice = opponent.copy(name = "Alice", pp = "9,120.50")

    /** Отдаёт настоящий кадр, но последующие сборки держит, пока тест не откроет [gate]. */
    private class GatedRenderer : GlanceRenderer {
        val gate = CompletableDeferred<Unit>()

        @Volatile
        var calls = 0

        override suspend fun render(context: Context, size: DpSize, content: @Composable () -> Unit): RemoteViews {
            val call = ++calls
            if (call > 1) gate.await()
            return RemoteViewsRenderer.render(context, size, content)
        }
    }

    /** Вторая сборка падает, остальные настоящие: как сбой Glance посреди работы экрана. */
    private class FailingSecondRenderer : GlanceRenderer {
        @Volatile
        var calls = 0

        override suspend fun render(context: Context, size: DpSize, content: @Composable () -> Unit): RemoteViews {
            if (++calls == 2) error("glance failed")
            return RemoteViewsRenderer.render(context, size, content)
        }
    }

    /** Считает сборки и отдаёт готовый пустой кадр: для проверок времени, без Glance. */
    private class CountingRenderer : GlanceRenderer {
        var calls = 0

        override suspend fun render(context: Context, size: DpSize, content: @Composable () -> Unit): RemoteViews {
            calls++
            return RemoteViews(context.packageName, android.R.layout.simple_list_item_1)
        }
    }

    private fun setPreview(content: @Composable () -> Unit) {
        composeRule.setContent {
            val host = LocalView.current
            SideEffect { probe.host = host }
            content()
        }
    }

    private fun awaitFrame(): View {
        composeRule.awaitUntil { (probe.frame()?.childCount ?: 0) > 0 }
        return checkNotNull(probe.frame()).getChildAt(0)
    }

    @Test
    fun `the real widget content renders and the pp text is measurable at 180 by 110`() {
        val model = profileModel(context, opponent)
        val root = renderGlance(context, size) { WidgetContent(model) }

        val pp = root.textViews().single { it.text.toString() == "9,083.81 pp" }

        assertTrue("pp has no width", pp.width > 0)
        assertEquals(1, pp.lineCount)
        assertTextFits(root, "9,083.81 pp", "180x110", WIDGET_PADDING.value)
    }

    @Test
    fun `the real compare widget content renders and its texts are measurable`() {
        val ready = CompareWidgetState.Ready(
            a = ComparePlayer("1", "Alice", "9,120.50", "#8,450"),
            b = ComparePlayer("2", "Bob", "8,800.10", "#9,001"),
            ppDifference = WidgetChange("+320.40", WidgetTrend.Up, "320.40"),
            leader = CompareSide.A,
            wins = "23 : 17",
            opponentId = "2",
            meId = "1",
            lastScore = null,
            updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
        )
        val model = compareModel(context, ready)
        val root = renderGlance(context, DpSize(270.dp, 180.dp)) { CompareContent(model) }

        assertTextFits(root, "9,120.50 pp", "270x180", WIDGET_PADDING.value)
        assertTextFits(root, "23 : 17", "270x180", WIDGET_PADDING.value)
    }

    @Test
    fun `a widget squeezed after it was composed shows up as ellipsized lines`() {
        // Раскладка посчитана под 180x110, а настоящий родитель уже: так выглядит «оценка не сошлась с измерением».
        val long = opponent.copy(name = "LongPlayerName", pp = "12,345.67", rank = "#123,456")
        val model = profileModel(context, long)
        val remoteViews = runBlocking {
            DirectGlanceRenderer.render(context, size) { WidgetContent(model) }
        }

        val fitting = applyAndLayout(context, remoteViews, size)
        val squeezed = applyAndLayout(context, remoteViews, DpSize(100.dp, 110.dp))

        assertTextFits(fitting, "12,345.67 pp", "fitting", WIDGET_PADDING.value)
        val ellipsized = squeezed.textViews().filter { checkNotNull(it.layout).getEllipsisCount(0) > 0 }
        assertTrue("nothing was ellipsized: ${squeezed.texts()}", ellipsized.isNotEmpty())
    }

    @Test
    fun `the fit check fails on an ellipsized row`() {
        val long = opponent.copy(name = "LongPlayerName", pp = "12,345.67", rank = "#123,456")
        val model = profileModel(context, long)
        val remoteViews = runBlocking {
            DirectGlanceRenderer.render(context, size) { WidgetContent(model) }
        }
        val squeezed = applyAndLayout(context, remoteViews, DpSize(100.dp, 110.dp))

        val error = assertThrows(AssertionError::class.java) {
            assertTextFits(squeezed, "12,345.67 pp", "squeezed", WIDGET_PADDING.value)
        }

        assertTrue(error.message.orEmpty(), "is clipped" in error.message.orEmpty())
    }

    @Test
    fun `the fit check fails on a row cut by the height of its view`() {
        val root = FrameLayout(context)
        // Строка 14 px высотой в окне 4 px: ширина и отступы в порядке, режет только высота.
        val label = TextView(context).apply {
            text = "Hello"
            textSize = 14f
        }
        root.addView(label, FrameLayout.LayoutParams(WRAP, 4))
        root.measure(
            View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, 200, 100)

        val error = assertThrows(AssertionError::class.java) { assertTextFits(root, "Hello", "short view", 0f) }

        assertTrue(error.message.orEmpty(), "is cut by its view" in error.message.orEmpty())
    }

    @Test
    fun `the preview shows the real widget inside the container`() {
        val model = profileModel(context, opponent)
        setPreview { WidgetGlancePreview(model, size) }

        awaitFrame()

        assertTrue("Opponent" in probe.texts())
        assertTrue("9,083.81 pp" in probe.texts())
    }

    @Test
    fun `preview keeps the previous frame while rebuilding`() {
        val renderer = GatedRenderer()
        val first = profileModel(context, opponent)
        val second = profileModel(context, alice)
        var model by mutableStateOf(first)
        setPreview { WidgetGlancePreview(model, size, renderer = renderer) }
        val before = awaitFrame()
        assertTrue("Opponent" in probe.texts())

        composeRule.runOnIdle { model = second }
        composeRule.mainClock.advanceTimeBy(DEBOUNCE_SETTLE_MILLIS)
        composeRule.awaitUntil { renderer.calls == 2 }

        // Новый кадр ещё собирается: на экране прежний, тот же `View`.
        assertEquals(1, checkNotNull(probe.frame()).childCount)
        assertSame(before, probe.frame()!!.getChildAt(0))
        assertTrue("Opponent" in probe.texts())

        renderer.gate.complete(Unit)
        composeRule.awaitUntil { "Alice" in probe.texts() }
        assertEquals(1, probe.frame()!!.childCount)
        assertNotSame(before, probe.frame()!!.getChildAt(0))
    }

    @Test
    fun `the container keeps the size of the old frame until the new frame is applied`() {
        val renderer = GatedRenderer()
        val model = profileModel(context, opponent)
        val bigger = DpSize(270.dp, 180.dp)
        var previewSize by mutableStateOf(size)
        setPreview { WidgetGlancePreview(model, previewSize, renderer = renderer) }
        val before = awaitFrame()
        assertPreviewSize(size)

        composeRule.runOnIdle { previewSize = bigger }
        composeRule.mainClock.advanceTimeBy(DEBOUNCE_SETTLE_MILLIS)
        composeRule.awaitUntil { renderer.calls == 2 }

        // Новый кадр ещё собирается: прежний кадр на экране, и контейнер остался размера прежнего кадра.
        assertSame(before, probe.frame()!!.getChildAt(0))
        assertPreviewSize(size)

        renderer.gate.complete(Unit)
        composeRule.awaitUntil { probe.frame()!!.getChildAt(0) !== before }
        assertPreviewSize(bigger)
    }

    private fun assertPreviewSize(expected: DpSize) {
        composeRule.onNodeWithTag(GLANCE_PREVIEW_TAG)
            .assertWidthIsEqualTo(expected.width)
            .assertHeightIsEqualTo(expected.height)
    }

    @Test
    fun `a render error keeps the previous frame and the screen alive`() {
        val renderer = FailingSecondRenderer()
        var model by mutableStateOf(profileModel(context, opponent))
        val third = profileModel(context, alice)
        setPreview { WidgetGlancePreview(model, size, renderer = renderer) }
        val before = awaitFrame()

        composeRule.runOnIdle { model = profileModel(context, alice.copy(name = "Broken")) }
        composeRule.mainClock.advanceTimeBy(DEBOUNCE_SETTLE_MILLIS)
        composeRule.awaitUntil { renderer.calls == 2 }
        composeRule.waitForIdle()

        assertSame(before, probe.frame()!!.getChildAt(0))
        assertTrue("Opponent" in probe.texts())

        // Следующая настройка собирается как обычно: превью не осталось сломанным.
        composeRule.runOnIdle { model = third }
        composeRule.awaitPreview(probe, "recovers after the error") { "Alice" in it }
    }

    @Test
    fun `rebuilds are debounced so that a dragged slider builds one frame`() {
        val renderer = CountingRenderer()
        var key by mutableStateOf(0)
        composeRule.mainClock.autoAdvance = false
        setPreview { GlancePreview(size, key, renderer = renderer) { Spacer(Modifier) } }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals("the first frame is built at once", 1, renderer.calls)

        // Один кадр на шаг: всего дольше паузы, но каждая новая настройка отменяет ожидание прежней.
        repeat(DRAG_STEPS) {
            composeRule.runOnIdle { key++ }
            composeRule.mainClock.advanceTimeByFrame()
        }
        assertEquals("nothing is rebuilt while the changes keep coming", 1, renderer.calls)

        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        assertEquals("one rebuild after the last change", 2, renderer.calls)
    }

    @Test
    fun `preview ignores taps`() {
        val application = shadowOf(context as Application)
        val model = profileModel(context, opponent)
        // Опыт без защиты: настоящий кадр по нажатию открывает приложение, иначе проверка ниже ничего не доказывает.
        val bare = renderGlance(context, size) { WidgetContent(model) }.clickableViews()
        assertTrue("the widget has nothing to tap", bare.isNotEmpty())
        bare.forEach { it.performClick() }
        assertNotNull("a tap on the bare widget opens the app", application.nextStartedActivity)

        setPreview { WidgetGlancePreview(model, size) }
        awaitFrame()
        val container = checkNotNull(probe.frame())
        composeRule.onNodeWithTag(GLANCE_PREVIEW_TAG).performClick()
        container.clickableViews().forEach { it.performClick() }
        container.getChildAt(0).performClick()

        assertNull("a tap on the preview must not start anything", application.nextStartedActivity)
        assertTrue("the preview keeps a click handler", container.clickableViews().isEmpty())
    }

    private fun View.clickableViews(): List<View> = buildList {
        if (hasOnClickListeners()) add(this@clickableViews)
        if (this@clickableViews is ViewGroup) {
            for (i in 0 until childCount) addAll(getChildAt(i).clickableViews())
        }
    }

    private companion object {
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val DRAG_STEPS = 10
        const val SETTLE_MILLIS = 300L
    }
}
