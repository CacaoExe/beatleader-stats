package io.github.nahaichukplaton.blstats.core.model

import kotlin.time.Duration

/** Результат операции репозитория. Исключения в UI не пробрасываются. */
sealed interface DataResult<out T> {
    data class Success<T>(val data: T) : DataResult<T>

    data class Failure(val error: DataError) : DataResult<Nothing>
}

sealed interface DataError {
    /** Нет сети, таймаут, обрыв соединения. */
    data object Network : DataError

    /** Сервер ответил 404: игрока, скора или карты нет. */
    data object NotFound : DataError

    /** Сервер ответил 429. [retryAfter] — через сколько можно повторить, если известно. */
    data class RateLimited(val retryAfter: Duration? = null) : DataError

    /** Всё остальное: 5xx, неожиданный формат ответа и т. п. */
    data class Unknown(val message: String? = null) : DataError
}

inline fun <T, R> DataResult<T>.map(transform: (T) -> R): DataResult<R> = when (this) {
    is DataResult.Success -> DataResult.Success(transform(data))
    is DataResult.Failure -> this
}

fun <T> DataResult<T>.getOrNull(): T? = (this as? DataResult.Success)?.data
