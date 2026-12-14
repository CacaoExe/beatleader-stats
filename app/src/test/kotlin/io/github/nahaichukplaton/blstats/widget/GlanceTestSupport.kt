@file:OptIn(ExperimentalGlanceRemoteViewsApi::class)

package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.DpSize
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.feature.settings.palette
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import kotlin.math.abs
import kotlin.math.roundToInt

// Общее для тестов, которые разбирают настоящий вывод Glance (`GlanceRemoteViews` -> `RemoteViews` -> `View`).

/** Сборка Glance на потоке теста: ту же `GlanceRemoteViews().compose` зовёт и [RemoteViewsRenderer]. */
internal val DirectGlanceRenderer = GlanceRenderer { context, size, content ->
    GlanceRemoteViews().compose(context, size) { content() }.remoteViews
}

/** Источник картинок без сети: `null`, поэтому модель получает те же заглушки, что и при сбое загрузки. */
internal class NoImageSource : WidgetImageSource {
    override suspend fun load(url: String?, sizePx: Int): Bitmap? = null
}

/**
 * Достаёт из дерева Compose-теста `View` с кадром превью. Хозяин ([host]) запоминается в `setContent`:
 * `SideEffect { probe.host = view }` с `LocalView.current`.
 */
internal class PreviewProbe {
    var host: View? = null

    fun frame(): ViewGroup? = host?.rootView?.findViewWithTag(GLANCE_PREVIEW_TAG)

    fun texts(): List<String> = frame()?.texts().orEmpty()
}

/**
 * Ждёт, пока текст превью удовлетворит [condition]. Пересборка кадра идёт с паузой на виртуальных часах теста, поэтому
 * часы сначала сдвигаются за паузу; сам кадр собирает Glance на фоновом потоке, его ждём по-настоящему.
 */
internal fun ComposeContentTestRule.awaitPreview(
    probe: PreviewProbe,
    what: String,
    condition: (List<String>) -> Boolean,
) {
    mainClock.advanceTimeBy(DEBOUNCE_SETTLE_MILLIS)
    try {
        awaitUntil { condition(probe.texts()) }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("preview never $what, it shows ${probe.texts()}", e)
    }
}

/**
 * Как `waitUntil`, но ещё пропускает очередь главного потока Robolectric (режим PAUSED): результат фонового потока
 * попадает в Compose через неё, сам `waitUntil` её не трогает.
 */
internal fun ComposeContentTestRule.awaitUntil(condition: () -> Boolean) {
    waitUntil(PREVIEW_TIMEOUT_MILLIS) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }
}

/** Контекст с масштабом шрифта системы [fontScale]: Glance читает его из конфигурации. */
internal fun contextWithFontScale(base: Context, fontScale: Float): Context =
    if (fontScale == 1f) {
        base
    } else {
        val configuration = Configuration(base.resources.configuration).apply { this.fontScale = fontScale }
        base.createConfigurationContext(configuration)
    }

/**
 * Закрепляет, как считает `sp` контекст с масштабом шрифта: с Android 14 (SDK 34+) нелинейно (24 sp при ×1,3 это 26,4,
 * а не 31,2: крупный текст растёт меньше), до него линейно. Оценки раскладки линейные, поэтому случаи ×1,3 гоняем на
 * обоих и проверяем, что прогон действительно на том масштабировании, ради которого написан.
 */
internal fun assertFontScaling(context: Context, linear: Boolean) {
    val metrics = context.resources.displayMetrics
    val measured = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, PROBE_SP, metrics)
    val expected = PROBE_SP * context.resources.configuration.fontScale * metrics.density
    assertEquals(
        "sp scaling (sdk ${Build.VERSION.SDK_INT}): $measured px for $PROBE_SP sp, linear would be $expected",
        linear,
        abs(measured - expected) < TOLERANCE_PX,
    )
}

private const val PROBE_SP = 24f

/** Модель виджета профиля так, как её собирает приложение (общий [WidgetModelBuilder]). */
internal fun profileModel(
    context: Context,
    state: WidgetState,
    config: WidgetConfig = WidgetConfig(),
    now: Instant = Instant.parse("2026-12-01T10:05:00Z"),
): WidgetModel = runBlocking {
    val builder = WidgetModelBuilder(context, NoImageSource(), MutableTestClock(now))
    val palette = ThemeChoice.Dusk.palette()
    val images = builder.images(config, state, palette)
    builder.model(config, state, TapTarget.App, palette, ButtonShapeChoice.Rounded, images)
}

/** Модель виджета сравнения так, как её собирает приложение (общий [CompareWidgetModelBuilder]). */
internal fun compareModel(
    context: Context,
    state: CompareWidgetState,
    config: CompareWidgetConfig = CompareWidgetConfig(),
    now: Instant = Instant.parse("2026-12-01T10:05:00Z"),
): CompareWidgetModel = runBlocking {
    val builder = CompareWidgetModelBuilder(context, NoImageSource(), MutableTestClock(now))
    val palette = ThemeChoice.Dusk.palette()
    val images = builder.images(config, state)
    builder.model(config, state, TapTarget.App, palette, ButtonShapeChoice.Rounded, images)
}

/** Накладывает [remoteViews] на контейнер размера [size] и раскладывает: так их видит лаунчер. */
internal fun applyAndLayout(
    context: Context,
    remoteViews: android.widget.RemoteViews,
    size: DpSize,
): FrameLayout {
    val density = context.resources.displayMetrics.density
    val width = (size.width.value * density).roundToInt()
    val height = (size.height.value * density).roundToInt()
    val root = FrameLayout(context)
    root.addView(remoteViews.apply(context, root))
    root.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
    )
    root.layout(0, 0, width, height)
    return root
}

/** Настоящий вывод Glance: [content] собирается на размер [size] (раскладку решает Glance) и раскладывается. */
internal fun renderGlance(context: Context, size: DpSize, content: @Composable () -> Unit): FrameLayout =
    applyAndLayout(context, runBlocking { DirectGlanceRenderer.render(context, size, content) }, size)

internal fun View.textViews(): List<TextView> = buildList {
    if (this@textViews is TextView) add(this@textViews)
    if (this@textViews is ViewGroup) {
        for (i in 0 until childCount) addAll(getChildAt(i).textViews())
    }
}

internal fun View.texts(): List<String> = textViews().map { it.text.toString() }

/** Границы [view] в координатах [root] в пикселях. */
internal fun boundsIn(view: View, root: View): Rect {
    var x = 0
    var y = 0
    var current: View? = view
    while (current != null && current !== root) {
        x += current.left
        y += current.top
        current = current.parent as? View
    }
    return Rect(x, y, x + view.width, y + view.height)
}

/**
 * Проверяет, что строка [text] в выводе Glance целая и внутри отступа [padDp]: одна на экране, одна строка, не
 * обрезана и без многоточия (Glance ставит `ellipsize`, когда текст не вошёл), не выше своей `View` и не за отступом.
 * Те же утверждения, что делал тест превью на Compose, только по настоящему выводу.
 */
internal fun assertTextFits(root: View, text: String, label: String, padDp: Float, times: Int = 1) {
    val views = root.textViews().filter { it.text.toString() == text }
    assertEquals("$label: '$text' is not shown $times time(s) (${root.texts()})", times, views.size)
    views.forEach { assertViewFits(root, it, text, label, padDp) }
}

private fun assertViewFits(root: View, view: android.widget.TextView, text: String, label: String, padDp: Float) {
    val density = root.resources.displayMetrics.density
    val pad = padDp * density
    val layout = checkNotNull(view.layout) { "$label: '$text' was not laid out" }
    val available = view.width - view.compoundPaddingLeft - view.compoundPaddingRight
    assertTrue(
        "$label: '$text' is clipped (${layout.getLineWidth(0)} vs $available)",
        layout.getLineWidth(0) <= available + TOLERANCE_PX && layout.getEllipsisCount(0) == 0,
    )
    assertFalse("$label: '$text' is cut off", layout.getLineEnd(0) < text.length)
    assertEquals("$label: '$text' wraps", 1, layout.lineCount)
    val textHeight = layout.height + view.compoundPaddingTop + view.compoundPaddingBottom
    assertTrue("$label: '$text' is cut by its view (${view.height} < $textHeight)", view.height >= textHeight)
    val bounds = boundsIn(view, root)
    assertTrue("$label: '$text' starts outside the padding", bounds.left >= pad - TOLERANCE_PX)
    assertTrue("$label: '$text' ends outside the padding", bounds.right <= root.width - pad + TOLERANCE_PX)
    assertTrue("$label: '$text' is cut at the top", bounds.top >= pad - TOLERANCE_PX)
    assertTrue("$label: '$text' is cut at the bottom", bounds.bottom <= root.height - pad + TOLERANCE_PX)
}

private const val TOLERANCE_PX = 0.5f

/** Сколько ждать кадр превью в тесте: Glance собирается на фоновом потоке. */
internal const val PREVIEW_TIMEOUT_MILLIS = 10_000L

/** Больше паузы перед пересборкой кадра превью (100 мс). */
internal const val DEBOUNCE_SETTLE_MILLIS = 300L
