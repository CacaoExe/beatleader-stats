package io.github.nahaichukplaton.blstats.core.network.beatsaver

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.network.http.RateLimitInterceptor
import io.github.nahaichukplaton.blstats.core.network.http.httpError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Zip-архив карты с CDN BeatSaver. Возвращает доменные модели, исключений не бросает. */
interface MapArchiveDataSource {
    /**
     * Окно превью из `Info.dat` архива по ссылке [downloadUrl] (`downloadUrl` карты).
     *
     * `Info.dat` лежит в конце архива, поэтому обычно скачиваются только его последние килобайты.
     * `Unknown`, если в архиве нет `Info.dat` или его не удалось разобрать.
     *
     * Отмена корутины сразу обрывает загрузку (и ожидание ответа, и чтение тела), новые запросы не уходят.
     */
    suspend fun getPreviewWindow(downloadUrl: String): DataResult<PreviewWindow>
}

internal class OkHttpMapArchiveDataSource(
    private val client: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher,
) : MapArchiveDataSource {
    override suspend fun getPreviewWindow(downloadUrl: String): DataResult<PreviewWindow> = withContext(ioDispatcher) {
        val url = downloadUrl.toHttpUrlOrNull()
        when (val infoDat = if (url == null) unknown("Malformed archive url") else fetchInfoDat(url)) {
            is DataResult.Failure -> infoDat
            is DataResult.Success ->
                parsePreviewWindow(infoDat.data.toString(Charsets.UTF_8))
                    ?.let { DataResult.Success(it) }
                    ?: unknown("Info.dat is not a JSON object")
        }
    }

    private suspend fun fetchInfoDat(url: HttpUrl): DataResult<ByteArray> = try {
        readFromTail(url) ?: get(url) { it.streamOrFailure() }
    } catch (e: ZipException) {
        unknown(e.message)
    } catch (_: IOException) {
        DataResult.Failure(DataError.Network)
    }

    /**
     * `null`, если из хвоста `Info.dat` не достать и архив нужно читать целиком.
     *
     * Пока архива нет в кэше CDN, на запрос с Range приходит `200` и файл целиком, а следующий запрос
     * уже получает `206`. Поэтому первый такой ответ обрываем и пробуем ещё раз; второй читаем как есть.
     */
    private suspend fun readFromTail(url: HttpUrl, retryOnFullResponse: Boolean = true): DataResult<ByteArray>? =
        when (val probe = probe(url, retryOnFullResponse)) {
            Probe.FullResponse -> readFromTail(url, retryOnFullResponse = false)
            is Probe.Size -> readTail(url, probe.size)
            is Probe.Done -> probe.result
        }

    /**
     * CDN не понимает суффиксный диапазон `bytes=-N`, поэтому сначала узнаём размер архива.
     *
     * Ответ пробы закрывается до следующего запроса: вложенных вызовов нет, каждый можно отменить отдельно.
     */
    private suspend fun probe(url: HttpUrl, retryOnFullResponse: Boolean): Probe =
        get(url, firstByte = 0, lastByte = 0) { response ->
            when {
                response.code == HttpURLConnection.HTTP_OK && retryOnFullResponse -> Probe.FullResponse
                response.code == HttpURLConnection.HTTP_PARTIAL ->
                    response.totalSize()?.let(Probe::Size) ?: Probe.Done(null)
                else -> Probe.Done(response.streamOrFailure())
            }
        }

    private suspend fun readTail(url: HttpUrl, size: Long): DataResult<ByteArray>? {
        val tailStart = (size - TAIL_SIZE).coerceAtLeast(0)
        return get(url, firstByte = tailStart, lastByte = size - 1) { response ->
            if (response.code == HttpURLConnection.HTTP_PARTIAL) {
                readEntryFromZipTail(response.readAtMost(TAIL_SIZE), tailStart, MAX_INFO_DAT_SIZE, ::isInfoDat)
                    ?.let { DataResult.Success(it) }
            } else {
                response.streamOrFailure()
            }
        }
    }

    /**
     * Выполняет запрос и разбирает ответ в [block], после чего закрывает его.
     *
     * `execute()` и чтение тела блокируют поток и отменой корутины не прерываются, а `Thread.interrupt`
     * портит общие соединения OkHttp. Поэтому отмена корутины вызывает `Call.cancel()`: он обрывает
     * запрос, и блокирующий вызов падает с `IOException`. Из-за отмены вместо него наружу
     * выходит `CancellationException`, а запрос, который ещё не ушёл, не отправляется вовсе.
     */
    private suspend fun <T> get(
        url: HttpUrl,
        firstByte: Long? = null,
        lastByte: Long? = null,
        block: (Response) -> T,
    ): T {
        // Архив в HTTP-кэш не кладём: он большой, а нужное из него уже лежит в Room.
        val request = Request.Builder().url(url).cacheControl(NO_STORE)
        if (firstByte != null && lastByte != null) request.header(HEADER_RANGE, "bytes=$firstByte-$lastByte")
        val call = client.newCall(request.build())
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            // Блокируем поток ioDispatcher прямо здесь, а отмена приходит с другого потока.
            continuation.resumeWith(runCatching { call.execute().use(block) })
        }
    }

    /** Ответ без диапазона — это архив целиком: читаем его потоком до `Info.dat`. */
    private fun Response.streamOrFailure(): DataResult<ByteArray> = if (isSuccessful) {
        readInfoDatFromStream(body.byteStream())
    } else {
        DataResult.Failure(httpError(code, header(RateLimitInterceptor.HEADER_RETRY_AFTER)))
    }

    private fun readInfoDatFromStream(stream: InputStream): DataResult<ByteArray> {
        val zip = ZipInputStream(stream)
        val entry = generateSequence { zip.nextEntry }.firstOrNull { !it.isDirectory && isInfoDat(it.name) }
        val bytes = entry?.let { zip.readAtMost(MAX_INFO_DAT_SIZE + 1) }
        return when {
            bytes == null -> unknown("Info.dat not found in the archive")
            bytes.size > MAX_INFO_DAT_SIZE -> unknown("Info.dat is too large")
            else -> DataResult.Success(bytes)
        }
    }

    /** Полный размер файла из `Content-Range: bytes 0-0/12345`. */
    private fun Response.totalSize(): Long? =
        header(HEADER_CONTENT_RANGE)?.substringAfterLast('/')?.toLongOrNull()?.takeIf { it > 0 }

    private fun Response.readAtMost(limit: Int): ByteArray = body.byteStream().readAtMost(limit)

    /** Итог пробы: либо ответ уже готов, либо нужен ещё один запрос. */
    private sealed interface Probe {
        /** `200` с файлом целиком вместо `206`: пробу нужно повторить. */
        data object FullResponse : Probe

        /** `206`: полный размер архива, хвост ещё не прочитан. */
        data class Size(val size: Long) : Probe

        /** Готовый результат; `null` — из хвоста `Info.dat` не достать. */
        data class Done(val result: DataResult<ByteArray>?) : Probe
    }

    private companion object {
        val NO_STORE: CacheControl = CacheControl.Builder().noStore().build()

        const val HEADER_RANGE = "Range"
        const val HEADER_CONTENT_RANGE = "Content-Range"

        /** На проверенных картах запись `Info.dat` начиналась не дальше 1,2 КБ от конца архива. */
        const val TAIL_SIZE = 16 * 1024

        /** Защита от zip-бомбы: настоящий `Info.dat` занимает единицы килобайт. */
        const val MAX_INFO_DAT_SIZE = 1024 * 1024
    }
}

private const val INFO_DAT = "Info.dat"

private fun isInfoDat(name: String): Boolean = name.equals(INFO_DAT, ignoreCase = true)

private fun unknown(message: String?): DataResult.Failure = DataResult.Failure(DataError.Unknown(message))

private fun InputStream.readAtMost(limit: Int): ByteArray {
    val buffer = ByteArray(limit)
    var size = 0
    while (size < limit) {
        val read = read(buffer, size, limit - size)
        if (read < 0) break
        size += read
    }
    return buffer.copyOf(size)
}
