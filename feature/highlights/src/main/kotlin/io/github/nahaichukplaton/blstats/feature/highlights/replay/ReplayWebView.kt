package io.github.nahaichukplaton.blstats.feature.highlights.replay

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.nahaichukplaton.blstats.feature.highlights.ReplayHighlight
import io.github.nahaichukplaton.blstats.feature.highlights.ReplayPhase

/**
 * Веб-просмотрщик реплеев BeatLeader, открытый на фрагменте превью.
 *
 * @param session номер загрузки: при его смене страница открывается заново.
 * @param onStarted реплей начал играть.
 * @param onWindowEnded реплей дошёл до конца фрагмента и встал на паузу.
 * @param onPageReloaded страница загрузилась (в том числе заново, в новом WebView после поворота).
 * @param onOpenExternal пользователь нажал в просмотрщике ссылку на другой сайт.
 */
@Composable
internal fun ReplayWebView(
    highlight: ReplayHighlight,
    session: Int,
    phase: ReplayPhase,
    onStarted: () -> Unit,
    onWindowEnded: () -> Unit,
    onPageReloaded: () -> Unit,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        // В превью Android Studio WebView не работает.
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }

    val currentOnStarted by rememberUpdatedState(onStarted)
    val currentOnWindowEnded by rememberUpdatedState(onWindowEnded)
    val currentOnPageReloaded by rememberUpdatedState(onPageReloaded)
    val currentPhase by rememberUpdatedState(phase)
    val currentOnOpenExternal by rememberUpdatedState(onOpenExternal)
    val currentHighlight by rememberUpdatedState(highlight)

    val context = LocalContext.current
    // Пока страница не нарисовалась, WebView белый; в тёмной теме это вспышка на весь экран.
    val backgroundColor = MaterialTheme.colorScheme.background.toArgb()
    val webView = remember(context) {
        createReplayWebView(
            context = context,
            onPageFinished = { view ->
                // Сначала фиксируем фазу и собираем скрипт, и только потом сообщаем модели о перезагрузке.
                val script = ReplayScript.forPhase(currentPhase, currentHighlight.stopAt)
                currentOnPageReloaded()
                view.evaluateJavascript(script, null)
            },
            onStarted = { currentOnStarted() },
            onWindowEnded = { currentOnWindowEnded() },
            onOpenExternal = { currentOnOpenExternal(it) },
        )
    }
    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(webView, backgroundColor) {
        webView.setBackgroundColor(backgroundColor)
    }
    LaunchedEffect(webView, highlight.url, session) {
        webView.loadUrl(highlight.url)
    }
    LaunchedEffect(webView, phase) {
        if (phase == ReplayPhase.Full) webView.evaluateJavascript(ReplayScript.watchFull, null)
    }
    // В фоне реплей не должен ни играть, ни рисоваться.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        webView.evaluateJavascript(ReplayScript.pause, null)
        webView.onPause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        webView.onResume()
        // В фоне реплей поставили на паузу: на фрагменте или в «целиком» его надо продолжить.
        if (phase == ReplayPhase.Playing || phase == ReplayPhase.Full) {
            webView.evaluateJavascript(ReplayScript.resume, null)
        }
    }

    AndroidView(factory = { webView }, modifier = modifier)
}

/**
 * JavaScript нужен самому просмотрщику (сцена на WebGL). Мост [ReplayBridge] только принимает
 * два уведомления без аргументов, а переходы на другие сайты из WebView уводятся в браузер.
 */
@SuppressLint("SetJavaScriptEnabled")
private fun createReplayWebView(
    context: Context,
    onPageFinished: (WebView) -> Unit,
    onStarted: () -> Unit,
    onWindowEnded: () -> Unit,
    onOpenExternal: (String) -> Unit,
): WebView = WebView(context).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    // Реплей стартует из скрипта, без нажатия пользователя.
    settings.mediaPlaybackRequiresUserGesture = false

    // Мост вызывается из потока WebView, а состояние экрана меняется только с главного.
    addJavascriptInterface(
        ReplayBridge(
            notifyStarted = { post { onStarted() } },
            notifyWindowEnded = { post { onWindowEnded() } },
        ),
        ReplayScript.BRIDGE_NAME,
    )
    webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            onPageFinished(view)
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            // Редирект внутри доменов BeatLeader — это всё ещё просмотрщик, в браузер его не отдаём.
            if (isReplayViewerHost(request.url.host)) return false
            val url = request.url.toString()
            if (isWebLink(url)) onOpenExternal(url)
            return true
        }
    }
}

/** Уведомления со страницы просмотрщика. */
private class ReplayBridge(
    private val notifyStarted: () -> Unit,
    private val notifyWindowEnded: () -> Unit,
) {
    @JavascriptInterface
    fun onStarted() = notifyStarted()

    @JavascriptInterface
    fun onWindowEnded() = notifyWindowEnded()
}
