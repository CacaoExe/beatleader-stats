package io.github.nahaichukplaton.blstats.core.network.http

import okhttp3.Interceptor
import okhttp3.Response
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * При ответе 429 повторяет запрос с паузой, не больше [MAX_RETRIES] раз.
 *
 * Пауза берётся из `Retry-After`, затем из `X-Rate-Limit-Reset` (BeatLeader), иначе растёт как 1–2–4 с.
 * Если повторы не помогли, наружу уходит последний ответ 429.
 * Если в успешном ответе `X-Rate-Limit-Remaining` меньше [LOW_REMAINING], ждёт до `X-Rate-Limit-Reset`.
 *
 * @param sleep как ждать; в тестах подменяется, чтобы не спать по-настоящему.
 */
internal class RateLimitInterceptor(
    private val sleep: (Duration) -> Unit = { Thread.sleep(it.inWholeMilliseconds) },
    private val now: () -> Instant = Instant::now,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        var attempt = 0
        while (response.code == HTTP_TOO_MANY_REQUESTS && attempt < MAX_RETRIES) {
            val pause = pauseBeforeRetry(
                attempt = attempt,
                retryAfterHeader = response.header(HEADER_RETRY_AFTER),
                resetHeader = response.header(HEADER_RATE_LIMIT_RESET),
            )
            response.close()
            sleep(pause)
            attempt++
            response = chain.proceed(chain.request())
        }
        if (response.isSuccessful) pauseBeforeLimit(response)
        return response
    }

    /** Лимит почти исчерпан: ждём до `X-Rate-Limit-Reset`, чтобы следующий запрос не получил 429. */
    private fun pauseBeforeLimit(response: Response) {
        val remaining = response.header(HEADER_RATE_LIMIT_REMAINING)?.trim()?.toIntOrNull()
        if (remaining != null && remaining < LOW_REMAINING) {
            untilReset(response.header(HEADER_RATE_LIMIT_RESET))?.let { sleep(it.coerceAtMost(MAX_PAUSE)) }
        }
    }

    private fun untilReset(resetHeader: String?): Duration? = resetHeader
        ?.let(::parseInstantOrNull)
        ?.let { (it.toEpochMilli() - now().toEpochMilli()).milliseconds }
        ?.takeIf { it > Duration.ZERO }

    /** Пауза перед повтором номер [attempt] (с 0). */
    fun pauseBeforeRetry(attempt: Int, retryAfterHeader: String?, resetHeader: String?): Duration {
        val fromRetryAfter = parseRetryAfter(retryAfterHeader)
        val fromReset = untilReset(resetHeader)
        val backoff = BASE_PAUSE * (1 shl attempt)
        return (fromRetryAfter ?: fromReset ?: backoff).coerceAtMost(MAX_PAUSE)
    }

    private fun parseInstantOrNull(value: String): Instant? = try {
        Instant.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }

    companion object {
        const val MAX_RETRIES = 3
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HEADER_RETRY_AFTER = "Retry-After"
        const val HEADER_RATE_LIMIT_RESET = "X-Rate-Limit-Reset"
        const val HEADER_RATE_LIMIT_REMAINING = "X-Rate-Limit-Remaining"
        const val LOW_REMAINING = 3
        val BASE_PAUSE = 1.seconds
        val MAX_PAUSE = 10.seconds

        /** `Retry-After` в секундах; дата в этом заголовке не поддерживается. */
        fun parseRetryAfter(header: String?): Duration? = header?.trim()?.toLongOrNull()?.takeIf { it > 0 }?.seconds
    }
}
