package io.github.nahaichukplaton.blstats.core.network.http

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.HttpURLConnection

/**
 * Выполняет запрос и превращает исключения сети в [DataResult.Failure].
 *
 * Тела ошибок у BeatLeader пустые, поэтому ошибка определяется только по HTTP-коду.
 */
internal suspend fun <T> apiCall(block: suspend () -> T): DataResult<T> = try {
    DataResult.Success(block())
} catch (e: HttpException) {
    DataResult.Failure(e.toDataError())
} catch (_: IOException) {
    DataResult.Failure(DataError.Network)
} catch (e: SerializationException) {
    DataResult.Failure(DataError.Unknown(e.message))
}

private fun HttpException.toDataError(): DataError =
    httpError(code(), response()?.headers()?.get(RateLimitInterceptor.HEADER_RETRY_AFTER))

/** Ошибка по HTTP-коду неуспешного ответа. [retryAfterHeader] — заголовок `Retry-After`, нужен для 429. */
internal fun httpError(code: Int, retryAfterHeader: String?): DataError = when (code) {
    HttpURLConnection.HTTP_NOT_FOUND -> DataError.NotFound
    RateLimitInterceptor.HTTP_TOO_MANY_REQUESTS ->
        DataError.RateLimited(retryAfter = RateLimitInterceptor.parseRetryAfter(retryAfterHeader))
    else -> DataError.Unknown("HTTP $code")
}
