package io.github.nahaichukplaton.blstats.background

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Периодическая фоновая проверка: вся работа в [BackgroundCheck], здесь только результат для WorkManager. */
@HiltWorker
class CheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val check: BackgroundCheck,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val shouldRetry = check.run()
        // Три неудачные попытки подряд — и ждём следующего часа, а не долбим API.
        return if (shouldRetry && runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()
    }

    companion object {
        const val MAX_ATTEMPTS = 3
    }
}
