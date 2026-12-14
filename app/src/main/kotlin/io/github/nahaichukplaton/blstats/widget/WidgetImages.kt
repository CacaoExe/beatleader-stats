package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** Откуда виджет берёт картинки; в тестах подменяется. */
interface WidgetImageSource {
    /** Картинка по [url], уменьшенная до [sizePx]; `null`, если адреса нет, загрузка не удалась или затянулась. */
    suspend fun load(url: String?, sizePx: Int): Bitmap?
}

/**
 * Coil из общего загрузчика приложения: берёт из кэша на диске, иначе из сети. Аппаратные битмапы выключены:
 * в RemoteViews их передать нельзя. Таймаут, чтобы медленная сеть не задерживала отрисовку виджета.
 */
internal class CoilWidgetImageSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetImageSource {
    override suspend fun load(url: String?, sizePx: Int): Bitmap? {
        if (url.isNullOrBlank()) return null
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(sizePx, sizePx)
            .allowHardware(false)
            .build()
        return withTimeoutOrNull(IMAGE_TIMEOUT) {
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)
                ?.image
                ?.toBitmap()
        }
    }

    private companion object {
        val IMAGE_TIMEOUT = 8.seconds
    }
}
