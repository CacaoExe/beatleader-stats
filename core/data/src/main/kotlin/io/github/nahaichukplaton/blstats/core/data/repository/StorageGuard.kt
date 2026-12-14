package io.github.nahaichukplaton.blstats.core.data.repository

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.CancellationException
import java.io.IOException
import javax.inject.Inject

/**
 * Куда репозитории пишут сбои хранилища, которые не должны ронять приложение. Реализация в logcat
 * ([AndroidDataLog]); в JVM-тестах без Robolectric `android.util.Log` недоступен, там подменяется записывающей.
 */
internal interface DataLog {
    fun warn(message: String, error: Throwable)
}

internal class AndroidDataLog @Inject constructor() : DataLog {
    override fun warn(message: String, error: Throwable) {
        Log.w(TAG, message, error)
    }

    private companion object {
        const val TAG = "DataStorage"
    }
}

/**
 * Сбой Room (`SQLiteFullException` при полном диске и другие) не должен доходить до `viewModelScope` и ронять
 * приложение: он становится `Failure(Unknown)`. Отмена корутины пробрасывается.
 */
@Suppress("TooGenericExceptionCaught")
internal inline fun <T> DataLog.guardStorage(what: String, block: () -> DataResult<T>): DataResult<T> = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    warn("Could not $what", e)
    DataResult.Failure(DataError.Unknown(e.message))
}

/**
 * Для записи, которая только кэширует уже полученное: сбой уходит в лог, а вызывающий отдаёт данные дальше.
 * Отмена корутины пробрасывается.
 */
@Suppress("TooGenericExceptionCaught")
internal inline fun DataLog.bestEffort(what: String, block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        warn("Could not $what", e)
    }
}

/**
 * Запись настройки в DataStore: `IOException` (в том числе при полном диске) уходит в лог. Экран читает поток
 * DataStore и показывает то, что реально сохранено, поэтому ошибку вызывающему не передаём.
 */
internal suspend fun DataStore<Preferences>.editOrLog(
    log: DataLog,
    what: String,
    transform: suspend (MutablePreferences) -> Unit,
) {
    try {
        edit(transform)
    } catch (e: IOException) {
        log.warn("Could not $what", e)
    }
}
