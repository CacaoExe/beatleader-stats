package io.github.nahaichukplaton.blstats

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import io.github.nahaichukplaton.blstats.background.WorkScheduler
import javax.inject.Inject

@HiltAndroidApp
class BlStatsApplication : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    /** `Lazy`: `WorkScheduler` берёт `WorkManager`, а тому нужна [workManagerConfiguration] с готовой фабрикой. */
    @Inject
    lateinit var scheduler: Lazy<WorkScheduler>

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        // Каналы уведомлений здесь не создаём: на Android 13+ это показало бы запрос разрешения при первом запуске.
        // Расписание сверяется при каждом запуске и при каждом включении или выключении уведомлений.
        scheduler.get().startSyncing()
    }
}
