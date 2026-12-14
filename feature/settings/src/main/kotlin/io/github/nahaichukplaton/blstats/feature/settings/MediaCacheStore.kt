package io.github.nahaichukplaton.blstats.feature.settings

import android.content.Context
import android.util.Log
import android.webkit.WebView
import coil3.SingletonImageLoader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/** Кэш интерфейса: обложки и аватары (Coil) и файлы просмотрщика реплеев (WebView). */
interface MediaCacheStore {
    suspend fun sizeBytes(): Long

    suspend fun clear()
}

internal class AndroidMediaCacheStore(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
    private val mainDispatcher: CoroutineDispatcher,
    private val clearWebView: () -> Unit = {
        WebView(context).apply {
            clearCache(true)
            destroy()
        }
    },
) : MediaCacheStore {
    private val imageLoader get() = SingletonImageLoader.get(context)

    /** Папку создаёт сам WebView; у разных версий Chromium внутри своя структура, поэтому считаем всё. */
    private val webViewCache get() = File(context.cacheDir, "WebView")

    override suspend fun sizeBytes(): Long = withContext(ioDispatcher) {
        val images = imageLoader.diskCache?.size ?: 0L
        val webView = webViewCache.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        images + webView
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun clear() {
        withContext(ioDispatcher) {
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
        // Кэш WebView общий для приложения, но очищается только через экземпляр и только в главном потоке.
        // WebView может быть отключён или обновляться (конструктор бросает): база и картинки уже очищены,
        // поэтому это не ошибка очистки.
        withContext(mainDispatcher) {
            try {
                clearWebView()
            } catch (e: RuntimeException) {
                Log.w(TAG, "the WebView cache was not cleared", e)
            }
        }
    }
}

private const val TAG = "MediaCacheStore"
