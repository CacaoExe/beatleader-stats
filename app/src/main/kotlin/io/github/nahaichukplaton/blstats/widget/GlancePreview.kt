@file:OptIn(ExperimentalGlanceRemoteViewsApi::class)

package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import io.github.nahaichukplaton.blstats.background.logFailure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/** Тег превью в тестах: и у узла Compose, и у `View` с кадром виджета. */
internal const val GLANCE_PREVIEW_TAG = "widget_preview"

/** Пауза перед пересборкой кадра: ползунок непрозрачности меняет модель каждый кадр, а нужен только последний. */
private val REBUILD_DEBOUNCE = 100.milliseconds

private const val TAG = "GlancePreview"

/** Превращает содержимое Glance в `RemoteViews`; в тестах подменяется. */
internal fun interface GlanceRenderer {
    suspend fun render(context: Context, size: DpSize, content: @Composable () -> Unit): RemoteViews
}

/** Настоящая сборка Glance вне главного потока: композиция не должна тормозить экран настройки. */
internal object RemoteViewsRenderer : GlanceRenderer {
    override suspend fun render(context: Context, size: DpSize, content: @Composable () -> Unit): RemoteViews =
        withContext(Dispatchers.Default) {
            GlanceRemoteViews().compose(context, size) { content() }.remoteViews
        }
}

/** Превью виджета профиля: то же содержимое, что рисует поставленный виджет. */
@Composable
internal fun WidgetGlancePreview(
    model: WidgetModel?,
    size: DpSize,
    modifier: Modifier = Modifier,
    renderer: GlanceRenderer = RemoteViewsRenderer,
) {
    if (model == null) {
        Spacer(modifier.size(size))
    } else {
        GlancePreview(size, model, modifier, renderer) { WidgetContent(model) }
    }
}

/** Превью виджета сравнения: то же содержимое, что рисует поставленный виджет. */
@Composable
internal fun CompareGlancePreview(
    model: CompareWidgetModel?,
    size: DpSize,
    modifier: Modifier = Modifier,
    renderer: GlanceRenderer = RemoteViewsRenderer,
) {
    if (model == null) {
        Spacer(modifier.size(size))
    } else {
        GlancePreview(size, model, modifier, renderer) { CompareContent(model) }
    }
}

/**
 * Настоящий виджет Glance в экране настройки: [content] собирается в `RemoteViews` и накладывается в контейнер так
 * же, как это делает лаунчер, поэтому тема дня и ночи берётся из текущей конфигурации (системной), а вёрстка и
 * подгонка строк — те же, что на домашнем экране. [key] — то, от чего зависит содержимое (модель): новая модель
 * пересобирает кадр, а прежний остаётся на экране (вместе со своим размером), пока не готов новый. Нажатия по
 * превью ничего не запускают.
 */
@Composable
internal fun GlancePreview(
    size: DpSize,
    key: Any,
    modifier: Modifier = Modifier,
    renderer: GlanceRenderer = RemoteViewsRenderer,
    content: @Composable () -> Unit,
) {
    val configuration = LocalConfiguration.current
    // Контекст activity нельзя: AppCompat ставит на неё фабрику разметки, `ImageView` Glance становится
    // `AppCompatImageView`, и `RemoteViews` не может вызвать на нём `setImageBitmap`. Лаунчер накладывает кадр с
    // обычным контекстом пакета, поэтому берём контекст приложения с текущей конфигурацией: день и ночь, масштаб шрифта
    // и размер экрана остаются теми же, что у экрана настройки.
    val baseContext = LocalContext.current
    val context = remember(baseContext, configuration) {
        baseContext.applicationContext.createConfigurationContext(configuration)
    }
    val currentContent by rememberUpdatedState(content)
    // Кадр хранится вместе с размером, под который он собран: контейнер меняет размер только вместе с кадром,
    // иначе прежний кадр, рассчитанный на прежний размер, на ~100 мс оказывался бы в новом и сплющивался.
    var frame by remember { mutableStateOf<PreviewFrame?>(null) }
    LaunchedEffect(key, size, configuration) {
        // Первый кадр сразу, дальше с паузой: новый ключ отменяет ожидание прежнего.
        if (frame != null) delay(REBUILD_DEBOUNCE)
        // Не собралось — прежний кадр остаётся, а экран настройки не падает из-за превью.
        renderer.renderOrNull(context, size) { currentContent() }?.let { frame = PreviewFrame(it, size) }
    }
    AndroidView(
        factory = { PreviewContainer(it) },
        modifier = modifier.size(frame?.size ?: size).testTag(GLANCE_PREVIEW_TAG),
        update = { container -> frame?.let { container.show(it.views, context) } },
    )
}

/** Собранный кадр виджета и размер, под который он собран. */
private class PreviewFrame(val views: RemoteViews, val size: DpSize)

private suspend fun GlanceRenderer.renderOrNull(
    context: Context,
    size: DpSize,
    content: @Composable () -> Unit,
): RemoteViews? = logFailure(TAG, "composing the widget preview") { render(context, size, content) }

/** Контейнер кадра: перехватывает нажатия, чтобы `PendingIntent` виджета не запускался из превью. */
private class PreviewContainer(context: Context) : FrameLayout(context) {
    private var shown: RemoteViews? = null

    init {
        tag = GLANCE_PREVIEW_TAG
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    /**
     * Новый кадр заменяет прежний только после того, как собран; не собрался — прежний остаётся. Накладывается с
     * [applyContext], а не с контекстом самого контейнера (activity): тот несёт фабрику разметки AppCompat.
     */
    @Suppress("TooGenericExceptionCaught")
    fun show(remoteViews: RemoteViews, applyContext: Context) {
        if (shown === remoteViews) return
        val view = try {
            remoteViews.apply(applyContext, this)
        } catch (e: RuntimeException) {
            Log.w(TAG, "the widget preview could not be applied, keeping the previous frame", e)
            return
        }
        view.disableTaps()
        removeAllViews()
        addView(view)
        shown = remoteViews
    }
}

/** Снимает обработчики нажатий, которые поставил `RemoteViews`: без них не сработают ни касание, ни TalkBack. */
private fun View.disableTaps() {
    setOnClickListener(null)
    isClickable = false
    isLongClickable = false
    if (this is ViewGroup) {
        for (i in 0 until childCount) getChildAt(i).disableTaps()
    }
}
